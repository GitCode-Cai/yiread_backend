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

    /**
     * 创建邀请链接
     */
    public InviteLinkResult createInviteLink(String userId) {
        this.getActiveUserOrThrow(userId);
        // 生成JWT令牌
        FriendInviteTokenCodec.IssuedInviteToken issued = this.friendInviteTokenCodec.issue(userId);
        // 构建邀请链接
        String link = this.buildInviteLink(issued.token());
        return new InviteLinkResult(link, issued.token(), issued.expireAt());
    }

    /**
     * 预览好友邀请
     */
    public InvitePreviewResult previewInvite(String inviteToken, String currentUserIdOrNull) {
        String inviterUserId = this.friendInviteTokenCodec.parseInviterUserIdOrThrow(inviteToken);
        UserDO inviter = this.getActiveUserOrThrow(inviterUserId);
        // 用户未登录
        if (currentUserIdOrNull == null) {
            return new InvitePreviewResult(inviter.getNick(), inviter.getAvatar(), true, null);
        }
        // 是否邀请自己
        if (Objects.equals(currentUserIdOrNull, inviterUserId)) {
            return new InvitePreviewResult(inviter.getNick(), inviter.getAvatar(), false, "SELF");
        }
        // 是否已是好友
        if (this.isFriend(currentUserIdOrNull, inviterUserId)) {
            return new InvitePreviewResult(inviter.getNick(), inviter.getAvatar(), false, "ALREADY_FRIEND");
        }
        // 是否已发送申请
        Optional<FriendApplyDO> existing = this.friendApplyDAO.findByFromUserIdAndToUserId(currentUserIdOrNull, inviterUserId);
        if (existing.isPresent() && existing.get().getStatus() == FriendApplyStatus.PENDING) {
            return new InvitePreviewResult(inviter.getNick(), inviter.getAvatar(), false, "ALREADY_SENT");
        }

        return new InvitePreviewResult(inviter.getNick(), inviter.getAvatar(), true, null);
    }

    /**
     * 申请添加好友
     */
    public ApplyResult apply(String fromUserId, String inviteToken, String remark) {
        String toUserId = this.friendInviteTokenCodec.parseInviterUserIdOrThrow(inviteToken);
        // 不能加自己为好友
        if (Objects.equals(fromUserId, toUserId)) {
            throw new YiReadException(ErrCodes.FRIEND_APPLY_SELF_NOT_ALLOWED);
        }
        // 用户未冻结
        this.getActiveUserOrThrow(fromUserId);
        this.getActiveUserOrThrow(toUserId);
        // 已经是好友
        if (this.isFriend(fromUserId, toUserId)) {
            return new ApplyResult(ApplyState.ALREADY_FRIEND);
        }
        // 已经发送过申请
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
        // 创建好友申请
        FriendApplyDO apply = new FriendApplyDO();
        apply.setFromUserId(fromUserId);
        apply.setToUserId(toUserId);
        apply.setStatus(FriendApplyStatus.PENDING);
        apply.setRemark(normalizeRemark(remark));
        // 防并发
        try {
            this.friendApplyDAO.saveAndFlush(apply);
        } catch (DataIntegrityViolationException ignored) {
        }
        if (apply.getId() != 0) {
            this.notificationManager.sendFriendApplyNotification(toUserId, fromUserId, apply);
        }
        return new ApplyResult(ApplyState.CREATED);
    }

    /**
     * 列出申请列表（收到的 + 自己发出的，所有状态）
     */
    public ApplyListResult listApplyInbox(String userId) {
        // 收到的申请
        List<FriendApplyDO> received = this.friendApplyDAO.findAllByToUserIdOrderByIdDesc(userId);
        List<ApplyInboxItem> receivedItems = new ArrayList<>(received.size());
        for (FriendApplyDO apply : received) {
            UserDO fromUser = this.userDAO.findById(apply.getFromUserId()).orElse(null);
            String nick = fromUser == null ? "" : fromUser.getNick();
            String avatar = fromUser == null ? null : fromUser.getAvatar();
            receivedItems.add(new ApplyInboxItem(apply.getId(), apply.getFromUserId(), nick, avatar, apply.getRemark(), apply.getStatus(), toInstant(apply.getTimeCreated())));
        }
        // 发出的申请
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

    /**
     * 接受或拒绝好友申请
     */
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

    /**
     * 获取好友 userId 列表
     */
    public List<String> getFriendUserIds(String userId) {
        List<FriendRelationDO> relations = this.friendRelationDAO.findAllByUserAIdOrUserBIdOrderByIdDesc(userId, userId);
        return relations.stream()
                .map(r -> Objects.equals(r.getUserAId(), userId) ? r.getUserBId() : r.getUserAId())
                .toList();
    }

    /**
     * 列出好友列表
     */
    public List<FriendListItem> listFriends(String userId) {
        List<FriendRelationDO> relations = this.friendRelationDAO.findAllByUserAIdOrUserBIdOrderByIdDesc(userId, userId);
        List<FriendListItem> result = new ArrayList<>(relations.size());
        // 将数据库DO转成VO返回给前端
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
        // 拒绝状态直接失败合适吗?
        if (apply.getStatus() == FriendApplyStatus.REJECTED) {
            return new ApplyDecideResult(ApplyDecideState.ALREADY_DECIDED);
        }

        // 创建双方好友关系
        UserPair pair = normalizePair(apply.getFromUserId(), apply.getToUserId());
        if (!this.friendRelationDAO.existsByUserAIdAndUserBId(pair.userAId(), pair.userBId())) {
            FriendRelationDO relation = new FriendRelationDO();
            relation.setUserAId(pair.userAId());
            relation.setUserBId(pair.userBId());
            // 防并发
            try {
                this.friendRelationDAO.saveAndFlush(relation);
            } catch (DataIntegrityViolationException ignored) {
            }
        }
        // 修改申请状态为接受
        apply.setStatus(FriendApplyStatus.ACCEPTED);
        apply.setTimeDecided(LocalDateTime.now());
        this.friendApplyDAO.save(apply);

        // 通知申请发送方：对方已通过了你的好友申请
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

    /**
     * 向好友发送"学了么"提醒（校验好友关系后落库 + SSE 推送）。
     */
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
