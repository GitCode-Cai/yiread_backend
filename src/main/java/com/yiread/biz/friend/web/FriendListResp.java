package com.yiread.biz.friend.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
@Schema(name = "FriendListResp", description = "好友列表响应")
public class FriendListResp {
    @Schema(description = "好友列表")
    private List<Item> items;

    @Data
    @AllArgsConstructor
    @Schema(name = "FriendListRespItem", description = "好友项")
    public static class Item {
        @Schema(description = "好友用户ID")
        private String friendUserId;
        @Schema(description = "好友昵称")
        private String nick;
        @Schema(description = "好友头像")
        private String avatar;
        @Schema(description = "是否在线")
        private boolean online;
        @Schema(description = "离线秒数，在线时为0")
        private long offlineSeconds;
        @Schema(description = "累计学习总秒数")
        private long studyTotalSeconds;
        @Schema(description = "成为好友时间（epoch毫秒）")
        private long timeCreated;
    }
}
