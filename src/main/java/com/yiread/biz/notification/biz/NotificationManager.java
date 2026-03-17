package com.yiread.biz.notification.biz;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.YiReadException;
import com.yiread.base.result.IdObfuscateUtils;
import com.yiread.biz.friend.dao.FriendApplyDAO;
import com.yiread.biz.friend.domain.FriendApplyDO;
import com.yiread.biz.notification.dao.NotificationDAO;
import com.yiread.biz.notification.domain.NotificationDO;
import com.yiread.biz.notification.domain.NotificationType;
import com.yiread.biz.user.dao.UserDAO;
import com.yiread.biz.user.domain.UserDO;
import com.yiread.infra.notify.SseEmitterRegistry;
import org.springframework.stereotype.Component;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
public class NotificationManager {

    private final NotificationDAO notificationDAO;
    private final FriendApplyDAO friendApplyDAO;
    private final UserDAO userDAO;
    private final SseEmitterRegistry sseEmitterRegistry;

    public NotificationManager(
            NotificationDAO notificationDAO,
            FriendApplyDAO friendApplyDAO,
            UserDAO userDAO,
            SseEmitterRegistry sseEmitterRegistry
    ) {
        this.notificationDAO = notificationDAO;
        this.friendApplyDAO = friendApplyDAO;
        this.userDAO = userDAO;
        this.sseEmitterRegistry = sseEmitterRegistry;
    }

    
    public void sendFriendApplyNotification(String toUserId, String fromUserId, FriendApplyDO apply) {
        
        NotificationDO notification = new NotificationDO();
        notification.setToUserId(toUserId);
        notification.setFromUserId(fromUserId);
        notification.setType(NotificationType.FRIEND_APPLY);
        notification.setRefId(apply.getId());
        this.notificationDAO.save(notification);

        
        UserDO fromUser = this.userDAO.findById(fromUserId).orElse(null);
        this.sseEmitterRegistry.send(toUserId, "friend_apply", new FriendApplyEvent(
                IdObfuscateUtils.obfuscateFriendApplyId(apply.getId()),
                fromUserId,
                fromUser == null ? "" : fromUser.getNick(),
                fromUser == null ? null : fromUser.getAvatar(),
                apply.getRemark()
        ));
    }

    
    public void sendFriendApplyAcceptedNotification(String toUserId, String fromUserId, FriendApplyDO apply) {
        
        NotificationDO notification = new NotificationDO();
        notification.setToUserId(toUserId);
        notification.setFromUserId(fromUserId);
        notification.setType(NotificationType.FRIEND_APPLY_ACCEPTED);
        notification.setRefId(apply.getId());
        this.notificationDAO.save(notification);

        
        UserDO fromUser = this.userDAO.findById(fromUserId).orElse(null);
        this.sseEmitterRegistry.send(toUserId, "friend_apply_accepted", new FriendApplyAcceptedEvent(
                IdObfuscateUtils.obfuscateFriendApplyId(apply.getId()),
                fromUserId,
                fromUser == null ? "" : fromUser.getNick(),
                fromUser == null ? null : fromUser.getAvatar()
        ));
    }

    
    public void sendStudyNudgeNotification(String toUserId, String fromUserId) {
        
        NotificationDO notification = new NotificationDO();
        notification.setToUserId(toUserId);
        notification.setFromUserId(fromUserId);
        notification.setType(NotificationType.STUDY_NUDGE);
        this.notificationDAO.save(notification);

        
        UserDO fromUser = this.userDAO.findById(fromUserId).orElse(null);
        this.sseEmitterRegistry.send(toUserId, "study_nudge", new StudyNudgeEvent(
                fromUserId,
                fromUser == null ? "" : fromUser.getNick(),
                fromUser == null ? null : fromUser.getAvatar()
        ));
    }

    
    public long countUnread(String userId) {
        return this.notificationDAO.countByToUserIdAndReadFalse(userId);
    }

    
    public void markAllAsRead(String userId) {
        this.notificationDAO.markAllAsRead(userId);
    }

    
    public void markAsRead(String userId, String notificationIdStr) {
        long id = IdObfuscateUtils.parseNotificationId(notificationIdStr);
        int updated = this.notificationDAO.markOneAsRead(id, userId);
        if (updated == 0) {
            throw new YiReadException(ErrCodes.ILLEGAL_ARGUMENT, "invalid notificationId: " + notificationIdStr);
        }
    }

    
    public InboxResult getInbox(String toUserId) {
        List<NotificationDO> notifications = this.notificationDAO.findAllByToUserIdOrderByIdDesc(toUserId);

        
        List<String> fromUserIds = notifications.stream()
                .map(NotificationDO::getFromUserId)
                
                .toList();
        Map<String, UserDO> userMap = this.userDAO.findAllByIdIn(fromUserIds).stream()
                .collect(Collectors.toMap(UserDO::getId, u -> u));

        
        List<Long> applyRefIds = notifications.stream()
                .filter(n -> (n.getType() == NotificationType.FRIEND_APPLY
                           || n.getType() == NotificationType.FRIEND_APPLY_ACCEPTED)
                        && n.getRefId() != null)
                .map(NotificationDO::getRefId)
                .distinct()
                .toList();
        Map<Long, FriendApplyDO> applyMap = applyRefIds.isEmpty()
                ? Map.of()
                : this.friendApplyDAO.findAllByIdIn(applyRefIds).stream()
                .collect(Collectors.toMap(FriendApplyDO::getId, a -> a));

        List<InboxItem> items = new ArrayList<>(notifications.size());
        for (NotificationDO n : notifications) {
            
            UserDO fromUser = userMap.get(n.getFromUserId());
            String fromUserNick = fromUser == null ? "" : fromUser.getNick();
            String fromUserAvatar = fromUser == null ? null : fromUser.getAvatar();
            
            String applyId = null;
            String applyStatus = null;
            if ((n.getType() == NotificationType.FRIEND_APPLY
                    || n.getType() == NotificationType.FRIEND_APPLY_ACCEPTED)
                    && n.getRefId() != null) {
                FriendApplyDO apply = applyMap.get(n.getRefId());
                if (apply != null) {
                    applyId = IdObfuscateUtils.obfuscateFriendApplyId(apply.getId());
                    applyStatus = apply.getStatus().name();
                }
            }
            
            items.add(new InboxItem(
                    IdObfuscateUtils.obfuscateNotificationId(n.getId()),
                    n.getType().name(),
                    n.getFromUserId(),
                    fromUserNick,
                    fromUserAvatar,
                    n.isRead(),
                    n.getTimeCreated() == null ? 0 : n.getTimeCreated().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                    applyId,
                    applyStatus
            ));
        }
        return new InboxResult(items);
    }

    public record InboxResult(List<InboxItem> items) {
    }

    public record InboxItem(
            String notificationId,
            String type,
            String fromUserId,
            String fromUserNick,
            String fromUserAvatar,
            boolean isRead,
            long timeCreated,
            String applyId,
            String applyStatus
    ) {
    }

    public record FriendApplyEvent(
            @JsonProperty("apply_id") String applyId,
            @JsonProperty("from_user_id") String fromUserId,
            @JsonProperty("from_user_nick") String fromUserNick,
            @JsonProperty("from_user_avatar") String fromUserAvatar,
            String remark
    ) {
    }

    public record StudyNudgeEvent(
            @JsonProperty("from_user_id") String fromUserId,
            @JsonProperty("from_user_nick") String fromUserNick,
            @JsonProperty("from_user_avatar") String fromUserAvatar
    ) {
    }

    public record FriendApplyAcceptedEvent(
            @JsonProperty("apply_id") String applyId,
            @JsonProperty("from_user_id") String fromUserId,
            @JsonProperty("from_user_nick") String fromUserNick,
            @JsonProperty("from_user_avatar") String fromUserAvatar
    ) {
    }
}
