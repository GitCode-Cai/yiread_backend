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
        @Schema(description = "最后在线时间（epoch 毫秒），用于前端计算离线时长；从未登录过则为 null")
        private Long lastSeenAt;
        @Schema(description = "好友学习统计与可见性")
        private StudyInfo study;
        @Schema(description = "与好友共同拥有的书籍列表")
        private List<CommonBook> commonBooks;
    }

    @Data
    @AllArgsConstructor
    @Schema(name = "FriendCommonBook", description = "与好友共同拥有的书籍")
    public static class CommonBook {
        @Schema(description = "当前用户侧的文档ID（可用于跳转阅读）")
        private String userDocId;
        @Schema(description = "书名（当前用户侧）")
        private String title;
        @Schema(description = "封面图URL")
        private String coverUrl;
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
