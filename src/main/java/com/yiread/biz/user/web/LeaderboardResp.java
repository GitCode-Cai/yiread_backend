package com.yiread.biz.user.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
@Schema(name = "LeaderboardResp", description = "学习时长排行榜响应")
public class LeaderboardResp {

    @Schema(description = "排行榜列表，按学习时长降序")
    private List<Item> items;

    @Data
    @AllArgsConstructor
    @Schema(name = "LeaderboardRespItem", description = "排行榜条目")
    public static class Item {
        @Schema(description = "名次，从1开始")
        private int rank;
        @Schema(description = "昵称")
        private String nick;
        @Schema(description = "头像URL")
        private String avatar;
        @Schema(description = "本榜单周期内的学习秒数")
        private long studySeconds;
        @Schema(description = "是否在线")
        private boolean online;
        @Schema(description = "是否为当前用户自己")
        private boolean isSelf;
    }
}
