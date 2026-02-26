package com.yiread.biz.friend.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
@Schema(name = "ApplyInboxResp", description = "好友申请收件箱")
public class ApplyInboxResp {
    @Schema(description = "申请列表")
    private List<Item> items;

    @Data
    @AllArgsConstructor
    @Schema(name = "ApplyInboxRespItem", description = "申请项")
    public static class Item {
        @Schema(description = "申请ID")
        private String applyId;
        @Schema(description = "申请人用户ID")
        private String fromUserId;
        @Schema(description = "申请人昵称")
        private String fromUserNick;
        @Schema(description = "申请人头像")
        private String fromUserAvatar;
        @Schema(description = "申请备注")
        private String remark;
        @Schema(description = "申请创建时间（epoch毫秒）")
        private long timeCreated;
    }
}
