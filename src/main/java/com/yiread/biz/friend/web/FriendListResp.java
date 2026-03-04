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
        @Schema(description = "好友学习统计与可见性")
        private StudyInfo study;
    }

    @Data
    @AllArgsConstructor
    @Schema(name = "FriendStudyInfo", description = "好友学习统计与可见性")
    public static class StudyInfo {
        @Schema(description = "近 24h 学习分钟数，好友设为隐藏时为 null")
        private Long last24hMinutes;
        @Schema(description = "近 24h 是否公开")
        private boolean last24hPublic;
        private Long last3dMinutes;
        private boolean last3dPublic;
        private Long last7dMinutes;
        private boolean last7dPublic;
        private Long last30dMinutes;
        private boolean last30dPublic;
        private Long totalMinutes;
        private boolean totalPublic;
    }
}
