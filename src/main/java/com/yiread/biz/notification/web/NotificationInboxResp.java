package com.yiread.biz.notification.web;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record NotificationInboxResp(List<Item> items) {

    public record Item(
            @JsonProperty("notification_id") String notificationId,
            @JsonProperty("type") String type,
            @JsonProperty("from_user_id") String fromUserId,
            @JsonProperty("from_user_nick") String fromUserNick,
            @JsonProperty("from_user_avatar") String fromUserAvatar,
            @JsonProperty("is_read") boolean isRead,
            @JsonProperty("time_created") long timeCreated,
            @JsonProperty("apply_id") String applyId,
            @JsonProperty("apply_status") String applyStatus
    ) {
    }
}
