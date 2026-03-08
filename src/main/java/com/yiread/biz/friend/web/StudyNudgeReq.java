package com.yiread.biz.friend.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class StudyNudgeReq {
    @NotBlank
    @JsonProperty("friend_user_id")
    private String friendUserId;

}
