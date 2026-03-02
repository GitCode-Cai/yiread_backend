package com.yiread.biz.user.web;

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

import java.util.ArrayList;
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
    @Operation(summary = "在线心跳", description = "上报在线心跳并累计学习总时长")
    public Result<HeartbeatResp> heartbeat(@Valid @RequestBody HeartbeatReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        UserManager.HeartbeatResult result = this.userManager.heartbeat(
                userId,
                req.getClientTs(),
                req.getSessionId(),
                req.getSeq(),
                req.getActive() == null || req.getActive());
        return Result.success(new HeartbeatResp(
                result.serverTime().toEpochMilli(),
                result.totalStudySeconds()));
    }

    @PostMapping("/leaderboard/study")
    @Operation(summary = "好友学习时长排行榜", description = "查询当前用户与好友的学习时长排行，支持日榜/三日榜/周榜/月榜/总榜")
    public Result<LeaderboardResp> studyLeaderboard(@Valid @RequestBody LeaderboardReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        List<UserManager.LeaderboardItem> items = this.userManager.getStudyLeaderboard(userId, req.getPeriod());
        List<LeaderboardResp.Item> respItems = new ArrayList<>(items.size());
        for (int i = 0; i < items.size(); i++) {
            UserManager.LeaderboardItem item = items.get(i);
            respItems.add(new LeaderboardResp.Item(
                    i + 1,
                    item.nick(),
                    item.avatar(),
                    item.studySeconds(),
                    item.online(),
                    item.isSelf()));
        }
        return Result.success(new LeaderboardResp(respItems));
    }
}