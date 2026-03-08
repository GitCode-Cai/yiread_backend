package com.yiread.biz.notification.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class MarkReadReq {
    @NotBlank
    @JsonProperty("notification_id")
    private String notificationId;
}
