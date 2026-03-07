package com.yiread.biz.friend.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;

public class StudyNudgeReq {
    @NotBlank
    @JsonProperty("friend_user_id")
    private String friendUserId;

    public String getFriendUserId() {
        return friendUserId;
    }
}
