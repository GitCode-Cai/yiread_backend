package com.yiread.biz.friend.biz;

import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.YiReadException;
import com.yiread.biz.friend.dao.FriendApplyDAO;
import com.yiread.biz.friend.dao.FriendRelationDAO;
import com.yiread.biz.friend.domain.FriendApplyDO;
import com.yiread.biz.friend.domain.FriendApplyStatus;
import com.yiread.biz.friend.domain.FriendRelationDO;
import com.yiread.biz.notification.biz.NotificationManager;
import com.yiread.biz.user.dao.UserDAO;
import com.yiread.biz.user.domain.UserDO;
import com.yiread.biz.user.domain.UserStatusType;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Component
public class FriendManager {
    private final FriendApplyDAO friendApplyDAO;
    private final FriendRelationDAO friendRelationDAO;
    private final FriendInviteTokenCodec friendInviteTokenCodec;
    private final UserDAO userDAO;
    private final NotificationManager notificationManager;
    private final String inviteFrontendUrl;

    public FriendManager(
            FriendApplyDAO friendApplyDAO,
            FriendRelationDAO friendRelationDAO,
            FriendInviteTokenCodec friendInviteTokenCodec,
            UserDAO userDAO,
            NotificationManager notificationManager,
            @Value("${friend.invite.frontend-url}") String inviteFrontendUrl
    ) {
        this.friendApplyDAO = friendApplyDAO;
        this.friendRelationDAO = friendRelationDAO;
        this.friendInviteTokenCodec = friendInviteTokenCodec;
        this.userDAO = userDAO;
        this.notificationManager = notificationManager;
        this.inviteFrontendUrl = inviteFrontendUrl;
    }

    
    public InviteLinkResult createInviteLink(String userId) {
        this.getActiveUserOrThrow(userId);
        
        FriendInviteTokenCodec.IssuedInviteToken issued = this.friendInviteTokenCodec.issue(userId);
        
        String link = this.buildInviteLink(issued.token());
        return new InviteLinkResult(link, issued.token(), issued.expireAt());
    }

    
    public InvitePreviewResult previewInvite(String inviteToken, String currentUserIdOrNull) {
        String inviterUserId = this.friendInviteTokenCodec.parseInviterUserIdOrThrow(inviteToken);
        UserDO inviter = this.getActiveUserOrThrow(inviterUserId);
        
        if (currentUserIdOrNull == null) {
            return new InvitePreviewResult(inviter.getNick(), inviter.getAvatar(), true, null);
        }
        
        if (Objects.equals(currentUserIdOrNull, inviterUserId)) {
            return new InvitePreviewResult(inviter.getNick(), inviter.getAvatar(), false, "SELF");
        }
        
        if (this.isFriend(currentUserIdOrNull, inviterUserId)) {
            return new InvitePreviewResult(inviter.getNick(), inviter.getAvatar(), false, "ALREADY_FRIEND");
        }
        
        Optional<FriendApplyDO> existing = this.friendApplyDAO.findByFromUserIdAndToUserId(currentUserIdOrNull, inviterUserId);
        if (existing.isPresent() && existing.get().getStatus() == FriendApplyStatus.PENDING) {
            return new InvitePreviewResult(inviter.getNick(), inviter.getAvatar(), false, "ALREADY_SENT");
        }

        return new InvitePreviewResult(inviter.getNick(), inviter.getAvatar(), true, null);
    }

    
    public ApplyResult apply(String fromUserId, String inviteToken, String remark) {
        String toUserId = this.friendInviteTokenCodec.parseInviterUserIdOrThrow(inviteToken);
        
        if (Objects.equals(fromUserId, toUserId)) {
            throw new YiReadException(ErrCodes.FRIEND_APPLY_SELF_NOT_ALLOWED);
        }
        
        this.getActiveUserOrThrow(fromUserId);
        this.getActiveUserOrThrow(toUserId);
        
        if (this.isFriend(fromUserId, toUserId)) {
            return new ApplyResult(ApplyState.ALREADY_FRIEND);
        }
        
        Optional<FriendApplyDO> existing = this.friendApplyDAO.findByFromUserIdAndToUserId(fromUserId, toUserId);
        if (existing.isPresent()) {
            FriendApplyDO apply = existing.get();
            return switch (apply.getStatus()) {
                case PENDING -> new ApplyResult(ApplyState.ALREADY_SENT);
                case ACCEPTED -> new ApplyResult(ApplyState.ALREADY_FRIEND);
                case REJECTED -> {
                    apply.setStatus(FriendApplyStatus.PENDING);
                    apply.setRemark(normalizeRemark(remark));
                    apply.setTimeDecided(null);
                    this.friendApplyDAO.save(apply);
                    this.notificationManager.sendFriendApplyNotification(toUserId, fromUserId, apply);
                    yield new ApplyResult(ApplyState.REOPENED);
                }
            };
        }
        
        FriendApplyDO apply = new FriendApplyDO();
        apply.setFromUserId(fromUserId);
        apply.setToUserId(toUserId);
        apply.setStatus(FriendApplyStatus.PENDING);
        apply.setRemark(normalizeRemark(remark));
        
        try {
            this.friendApplyDAO.saveAndFlush(apply);
        } catch (DataIntegrityViolationException ignored) {
        }
        if (apply.getId() != 0) {
            this.notificationManager.sendFriendApplyNotification(toUserId, fromUserId, apply);
        }
        return new ApplyResult(ApplyState.CREATED);
    }

    
    public ApplyListResult listApplyInbox(String userId) {
        
        List<FriendApplyDO> received = this.friendApplyDAO.findAllByToUserIdOrderByIdDesc(userId);
        List<ApplyInboxItem> receivedItems = new ArrayList<>(received.size());
        for (FriendApplyDO apply : received) {
            UserDO fromUser = this.userDAO.findById(apply.getFromUserId()).orElse(null);
            String nick = fromUser == null ? "" : fromUser.getNick();
            String avatar = fromUser == null ? null : fromUser.getAvatar();
            receivedItems.add(new ApplyInboxItem(apply.getId(), apply.getFromUserId(), nick, avatar, apply.getRemark(), apply.getStatus(), toInstant(apply.getTimeCreated())));
        }
        
        List<FriendApplyDO> sent = this.friendApplyDAO.findAllByFromUserIdOrderByIdDesc(userId);
        List<ApplySentItem> sentItems = new ArrayList<>(sent.size());
        for (FriendApplyDO apply : sent) {
            UserDO toUser = this.userDAO.findById(apply.getToUserId()).orElse(null);
            String nick = toUser == null ? "" : toUser.getNick();
            String avatar = toUser == null ? null : toUser.getAvatar();
            sentItems.add(new ApplySentItem(apply.getId(), apply.getToUserId(), nick, avatar, apply.getRemark(), apply.getStatus(), toInstant(apply.getTimeCreated())));
        }
        return new ApplyListResult(receivedItems, sentItems);
    }

    
    @Transactional
    public ApplyDecideResult decideApply(String userId, long applyId, DecideAction action) {
        FriendApplyDO apply = this.friendApplyDAO.findById(applyId)
                .orElseThrow(() -> new YiReadException(ErrCodes.FRIEND_APPLY_NOT_FOUND, applyId));
        if (!Objects.equals(apply.getToUserId(), userId)) {
            throw new YiReadException(ErrCodes.FRIEND_APPLY_NO_PERMISSION);
        }

        return switch (action) {
            case ACCEPT -> this.acceptApply(apply);
            case REJECT -> this.rejectApply(apply);
        };
    }

    
    public List<String> getFriendUserIds(String userId) {
        List<FriendRelationDO> relations = this.friendRelationDAO.findAllByUserAIdOrUserBIdOrderByIdDesc(userId, userId);
        return relations.stream()
                .map(r -> Objects.equals(r.getUserAId(), userId) ? r.getUserBId() : r.getUserAId())
                .toList();
    }

    
    public List<FriendListItem> listFriends(String userId) {
        List<FriendRelationDO> relations = this.friendRelationDAO.findAllByUserAIdOrUserBIdOrderByIdDesc(userId, userId);
        List<FriendListItem> result = new ArrayList<>(relations.size());
        
        for (FriendRelationDO relation : relations) {
            String friendUserId = Objects.equals(relation.getUserAId(), userId) ? relation.getUserBId() : relation.getUserAId();
            UserDO user = this.userDAO.findById(friendUserId).orElse(null);
            if (user == null) {
                continue;
            }
            result.add(new FriendListItem(friendUserId, user.getNick(), user.getAvatar(), relation.getTimeCreated()));
        }
        return result;
    }


    private ApplyDecideResult acceptApply(FriendApplyDO apply) {
        if (apply.getStatus() == FriendApplyStatus.ACCEPTED) {
            return new ApplyDecideResult(ApplyDecideState.ACCEPTED);
        }
        
        if (apply.getStatus() == FriendApplyStatus.REJECTED) {
            return new ApplyDecideResult(ApplyDecideState.ALREADY_DECIDED);
        }

        
        UserPair pair = normalizePair(apply.getFromUserId(), apply.getToUserId());
        if (!this.friendRelationDAO.existsByUserAIdAndUserBId(pair.userAId(), pair.userBId())) {
            FriendRelationDO relation = new FriendRelationDO();
            relation.setUserAId(pair.userAId());
            relation.setUserBId(pair.userBId());
            
            try {
                this.friendRelationDAO.saveAndFlush(relation);
            } catch (DataIntegrityViolationException ignored) {
            }
        }
        
        apply.setStatus(FriendApplyStatus.ACCEPTED);
        apply.setTimeDecided(LocalDateTime.now());
        this.friendApplyDAO.save(apply);

        
        this.notificationManager.sendFriendApplyAcceptedNotification(
                apply.getFromUserId(),
                apply.getToUserId(),
                apply
        );

        return new ApplyDecideResult(ApplyDecideState.ACCEPTED);
    }

    private ApplyDecideResult rejectApply(FriendApplyDO apply) {
        if (apply.getStatus() == FriendApplyStatus.REJECTED) {
            return new ApplyDecideResult(ApplyDecideState.REJECTED);
        }
        if (apply.getStatus() == FriendApplyStatus.ACCEPTED) {
            return new ApplyDecideResult(ApplyDecideState.ALREADY_DECIDED);
        }

        apply.setStatus(FriendApplyStatus.REJECTED);
        apply.setTimeDecided(LocalDateTime.now());
        this.friendApplyDAO.save(apply);
        return new ApplyDecideResult(ApplyDecideState.REJECTED);
    }

    
    public void sendStudyNudge(String userId, String friendUserId) {
        if (Objects.equals(userId, friendUserId)) {
            throw new YiReadException(ErrCodes.ILLEGAL_ARGUMENT, "不能向自己发送提醒");
        }
        if (!this.isFriend(userId, friendUserId)) {
            throw new YiReadException(ErrCodes.FRIEND_NOT_FRIEND);
        }
        this.notificationManager.sendStudyNudgeNotification(friendUserId, userId);
    }

    private String buildInviteLink(String token) {
        String separator = this.inviteFrontendUrl.contains("?") ? "&" : "?";
        return this.inviteFrontendUrl + separator + "inviteToken=" + URLEncoder.encode(token, StandardCharsets.UTF_8);
    }

    private UserDO getActiveUserOrThrow(String userId) {
        UserDO user = this.userDAO.findById(userId).orElseThrow(() -> new YiReadException(ErrCodes.FRIEND_INVITER_NOT_AVAILABLE));
        if (user.getStatus() != UserStatusType.ACTIVE) {
            throw new YiReadException(ErrCodes.FRIEND_INVITER_NOT_AVAILABLE);
        }
        return user;
    }

    private boolean isFriend(String user1, String user2) {
        UserPair pair = normalizePair(user1, user2);
        return this.friendRelationDAO.existsByUserAIdAndUserBId(pair.userAId(), pair.userBId());
    }

    private static UserPair normalizePair(String user1, String user2) {
        if (user1.compareTo(user2) <= 0) {
            return new UserPair(user1, user2);
        }
        return new UserPair(user2, user1);
    }

    private static String normalizeRemark(String remark) {
        if (remark == null) {
            return null;
        }
        String normalized = remark.trim();
        return normalized.isEmpty() ? null : normalized;
    }

    public record InviteLinkResult(
            String inviteLink,
            String inviteToken,
            Instant expireAt
    ) {
    }

    public record InvitePreviewResult(
            String inviterNick,
            String inviterAvatar,
            boolean canApply,
            String reason
    ) {
    }

    public record ApplyResult(
            ApplyState state
    ) {
    }

    public enum ApplyState {
        CREATED,
        ALREADY_SENT,
        ALREADY_FRIEND,
        REOPENED
    }

    public record ApplyListResult(
            List<ApplyInboxItem> received,
            List<ApplySentItem> sent
    ) {
    }

    public record ApplyInboxItem(
            long applyId,
            String fromUserId,
            String fromUserNick,
            String fromUserAvatar,
            String remark,
            FriendApplyStatus status,
            Instant timeCreated
    ) {
    }

    public record ApplySentItem(
            long applyId,
            String toUserId,
            String toUserNick,
            String toUserAvatar,
            String remark,
            FriendApplyStatus status,
            Instant timeCreated
    ) {
    }

    public enum DecideAction {
        ACCEPT,
        REJECT
    }

    public record ApplyDecideResult(
            ApplyDecideState state
    ) {
    }

    public enum ApplyDecideState {
        ACCEPTED,
        REJECTED,
        ALREADY_DECIDED
    }

    public record FriendListItem(
            String friendUserId,
            String nick,
            String avatar,
            Instant timeCreated
    ) {
    }

    private record UserPair(
            String userAId,
            String userBId
    ) {
    }

    private static Instant toInstant(LocalDateTime ldt) {
        return ldt == null ? null : ldt.atZone(ZoneId.systemDefault()).toInstant();
    }

}
