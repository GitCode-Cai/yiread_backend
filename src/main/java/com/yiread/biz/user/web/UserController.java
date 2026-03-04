package com.yiread.biz.user.web;

import com.yiread.base.err.YiReadException;
import com.yiread.base.result.Result;
import com.yiread.base.web.LoginState;
import com.yiread.base.web.RequestInfo;
import com.yiread.biz.user.biz.UserManager;
import com.yiread.infra.wechat.WxProxy;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(value = "/user", consumes = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "user", description = "用户与登录接口")
public class UserController {
    @Resource
    private UserManager userManager;

    @PostMapping("/login")
    @Operation(summary = "邀请码登录", description = "使用邀请码登录并获取登录token")
    public Result<LoginResp> login(@Valid @RequestBody LoginReq req) {
        String userId = this.userManager.getUserIdByInviteCode(req.getInviteCode());
        String token = LoginState.buildLoginToken(userId);
        return Result.success(new LoginResp(token));
    }

    @PostMapping("/wxlogin")
    @Operation(summary = "微信登录参数", description = "获取微信登录所需参数")
    public Result<WxLoginResp> wxlogin() {
        WxProxy.WxLoginParams params = this.userManager.buildWxLoginParams();
        return Result.success(new WxLoginResp(
                params.appId(),
                params.redirectUri(),
                params.state(),
                params.state()
        ));
    }

    @PostMapping("/wxlogin_status")
    @Operation(summary = "微信登录状态", description = "查询微信登录状态并返回token")
    public Result<LoginStatusResp> wxloginStatus(@Valid @RequestBody LoginStatusReq req) {
        String userId = this.userManager.queryWxLoginState(req.getStatusToken());
        boolean login = userId != null;
        String token = login ? LoginState.buildLoginToken(userId) : null;
        return Result.success(new LoginStatusResp(login, token));
    }

    @PostMapping("/info")
    @Operation(summary = "用户信息", description = "获取当前用户信息")
    public Result<InfoResp> info() {
        String userId = RequestInfo.getUserIdOrThrow();

        UserManager.UserInfo userInfo = this.userManager.getUserInfo(userId);

        return Result.success(new InfoResp(
                userInfo.nick(),
                userInfo.avatar(),
                userInfo.quota().tokenRemaining(),
                userInfo.quota().tokenUsed()));
    }

    @PostMapping("/presence/heartbeat")
    @Operation(summary = "在线心跳", description = "上报在线心跳并刷新在线状态")
    public Result<HeartbeatResp> heartbeat(@Valid @RequestBody HeartbeatReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        UserManager.HeartbeatResult result = this.userManager.heartbeat(
                userId,
                req.getClientTimestamp(),
                req.getSessionId(),
                req.getHeartbeatCount(),
                true);
        return Result.success(new HeartbeatResp(
                result.serverTime().toEpochMilli()));
    }

    @PostMapping("/leaderboard/study")
    @Operation(summary = "好友学习时长排行榜", description = "一次返回日榜/3日榜/7日榜/30日榜/总榜，以及当前用户统计和可查看权限")
    public Result<LeaderboardResp> studyLeaderboard() {
        String userId = RequestInfo.getUserIdOrThrow();
        UserManager.StudyLeaderboardResult result = this.userManager.getStudyLeaderboard(userId);
        return Result.success(new LeaderboardResp(
                new LeaderboardResp.Stats(
                        result.stats().last24hMinutes(),
                        result.stats().last3dMinutes(),
                        result.stats().last7dMinutes(),
                        result.stats().last30dMinutes(),
                        result.stats().totalMinutes()),
                new LeaderboardResp.Rankings(
                        this.toRespItems(result.rankings().last24h()),
                        this.toRespItems(result.rankings().last3d()),
                        this.toRespItems(result.rankings().last7d()),
                        this.toRespItems(result.rankings().last30d()),
                        this.toRespItems(result.rankings().total())),
                new LeaderboardResp.Permissions(
                        result.permissions().last24hCanView(), result.permissions().last24hCanHide(),
                        result.permissions().last3dCanView(),  result.permissions().last3dCanHide(),
                        result.permissions().last7dCanView(),  result.permissions().last7dCanHide(),
                        result.permissions().last30dCanView(), result.permissions().last30dCanHide(),
                        result.permissions().totalCanView(),   result.permissions().totalCanHide()),
                result.updatedAt().toString()));
    }

    @PostMapping("/leaderboard/study/visibility")
    @Operation(summary = "修改排行榜可见性", description = "设置当前用户各周期学习时长的公开/隐藏状态，不传的字段保持不变")
    public Result<Void> updateLeaderboardVisibility(@Valid @RequestBody UpdateVisibilityReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        try {
            this.userManager.updateLeaderboardVisibility(userId, req.getPeriod(), req.getIsPublic());
        } catch (YiReadException e) {
            return Result.fail(e.getErrCode().name(), e.getMessage());
        }
        return Result.success(null);
    }

    private List<LeaderboardResp.Item> toRespItems(List<UserManager.LeaderboardEntry> entries) {
        return entries.stream()
                .map(e -> new LeaderboardResp.Item(
                        e.userAvatar(),
                        e.name(),
                        e.minutes(),
                        e.rank()))
                .toList();
    }

}
