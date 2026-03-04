package com.yiread.biz.user.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
@Schema(name = "LeaderboardResp", description = "学习时长排行榜响应")
public class LeaderboardResp {

    @Schema(description = "当前用户学习统计（单位：分钟）")
    private Stats stats;

    @Schema(description = "各周期排行榜（每页固定5条）")
    private Rankings rankings;

    @Schema(description = "当前用户各周期是否可查看排行榜")
    private Permissions permissions;

    @JsonProperty("updated_at")
    @Schema(description = "数据更新时间（ISO-8601）")
    private String updatedAt;

    @Data
    @AllArgsConstructor
    @Schema(name = "LeaderboardRespStats", description = "当前用户学习统计")
    public static class Stats {
        @JsonProperty("last_24h_minutes")
        private long last24hMinutes;

        @JsonProperty("last_3d_minutes")
        private long last3dMinutes;

        @JsonProperty("last_7d_minutes")
        private long last7dMinutes;

        @JsonProperty("last_30d_minutes")
        private long last30dMinutes;

        @JsonProperty("total_minutes")
        private long totalMinutes;
    }

    @Data
    @AllArgsConstructor
    @Schema(name = "LeaderboardRespRankings", description = "各周期排行榜")
    public static class Rankings {
        @JsonProperty("last_24h")
        private List<Item> last24h;

        @JsonProperty("last_3d")
        private List<Item> last3d;

        @JsonProperty("last_7d")
        private List<Item> last7d;

        @JsonProperty("last_30d")
        private List<Item> last30d;

        @JsonProperty("total")
        private List<Item> total;
    }

    @Data
    @AllArgsConstructor
    @Schema(name = "LeaderboardRespPermissions", description = "可查看权限及隐藏能力")
    public static class Permissions {
        @JsonProperty("last_24h_can_view")
        private boolean last24hCanView;

        @JsonProperty("last_24h_can_hide")
        @Schema(description = "日榜是否可切换为隐藏（公开后24小时内为false）")
        private boolean last24hCanHide;

        @JsonProperty("last_3d_can_view")
        private boolean last3dCanView;

        @JsonProperty("last_3d_can_hide")
        @Schema(description = "3日榜是否可切换为隐藏（公开后24小时内为false）")
        private boolean last3dCanHide;

        @JsonProperty("last_7d_can_view")
        private boolean last7dCanView;

        @JsonProperty("last_7d_can_hide")
        @Schema(description = "7日榜是否可切换为隐藏（公开后24小时内为false）")
        private boolean last7dCanHide;

        @JsonProperty("last_30d_can_view")
        private boolean last30dCanView;

        @JsonProperty("last_30d_can_hide")
        @Schema(description = "30日榜是否可切换为隐藏（公开后24小时内为false）")
        private boolean last30dCanHide;

        @JsonProperty("total_can_view")
        private boolean totalCanView;

        @JsonProperty("total_can_hide")
        @Schema(description = "总榜是否可切换为隐藏（公开后24小时内为false）")
        private boolean totalCanHide;
    }

    @Data
    @AllArgsConstructor
    @Schema(name = "LeaderboardRespItem", description = "排行榜条目")
    public static class Item {
        @JsonProperty("user_avatar")
        @Schema(description = "头像URL")
        private String userAvatar;

        @Schema(description = "昵称")
        private String name;

        @Schema(description = "本榜单周期内学习分钟数")
        private long minutes;

        @Schema(description = "名次，从1开始")
        private int rank;
    }
}
