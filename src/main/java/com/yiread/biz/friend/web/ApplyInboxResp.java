package com.yiread.biz.friend.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
@Schema(name = "ApplyInboxResp", description = "好友申请列表")
public class ApplyInboxResp {

    @Schema(description = "收到的申请")
    private List<ReceivedItem> received;

    @Schema(description = "发出的申请")
    private List<SentItem> sent;

    @Data
    @AllArgsConstructor
    @Schema(name = "ApplyInboxReceivedItem", description = "收到的申请项")
    public static class ReceivedItem {
        @JsonProperty("apply_id")
        @Schema(description = "申请ID")
        private String applyId;

        @JsonProperty("from_user_id")
        @Schema(description = "申请人用户ID")
        private String fromUserId;

        @JsonProperty("from_user_nick")
        @Schema(description = "申请人昵称")
        private String fromUserNick;

        @JsonProperty("from_user_avatar")
        @Schema(description = "申请人头像")
        private String fromUserAvatar;

        @Schema(description = "申请备注")
        private String remark;

        @Schema(description = "申请状态：PENDING / ACCEPTED / REJECTED")
        private String status;

        @JsonProperty("time_created")
        @Schema(description = "申请创建时间（epoch毫秒）")
        private long timeCreated;
    }

    @Data
    @AllArgsConstructor
    @Schema(name = "ApplyInboxSentItem", description = "发出的申请项")
    public static class SentItem {
        @JsonProperty("apply_id")
        @Schema(description = "申请ID")
        private String applyId;

        @JsonProperty("to_user_id")
        @Schema(description = "被申请人用户ID")
        private String toUserId;

        @JsonProperty("to_user_nick")
        @Schema(description = "被申请人昵称")
        private String toUserNick;

        @JsonProperty("to_user_avatar")
        @Schema(description = "被申请人头像")
        private String toUserAvatar;

        @Schema(description = "申请备注")
        private String remark;

        @Schema(description = "申请状态：PENDING / ACCEPTED / REJECTED")
        private String status;

        @JsonProperty("time_created")
        @Schema(description = "申请创建时间（epoch毫秒）")
        private long timeCreated;
    }
}
