package com.yiread.biz.user.biz;

import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.YiReadException;
import com.yiread.biz.user.dao.UserAuthDAO;
import com.yiread.biz.user.dao.UserDAO;
import com.yiread.biz.user.dao.UserTokenQuotaDAO;
import com.yiread.biz.user.domain.*;
import com.yiread.infra.wechat.WxProxy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

@Slf4j
@Component
public class UserManager {
    //    private static final Map<String /* token */, String /* userId */> wxLoginStatusMap = new HashMap<>();
    private static final int DEFAULT_USER_TOKEN_QUOTA = 1000000;

    private final UserDAO userDAO;
    private final UserTokenQuotaDAO userTokenQuotaDAO;
    private final UserAuthDAO userAuthDAO;
    private final StringRedisTemplate redisTemplate;
    private final WxProxy wxProxy;
    private final ZoneId appTimeZone;

    public UserManager(UserDAO userDAO, UserTokenQuotaDAO userTokenQuotaDAO, UserAuthDAO userAuthDAO, StringRedisTemplate redisTemplate, WxProxy wxProxy, @Value("${app.timezone}") ZoneId appTimeZone) {
        this.userDAO = userDAO;
        this.userTokenQuotaDAO = userTokenQuotaDAO;
        this.userAuthDAO = userAuthDAO;
        this.redisTemplate = redisTemplate;
        this.wxProxy = wxProxy;
        this.appTimeZone = appTimeZone;
    }

    public WxProxy.WxLoginParams buildWxLoginParams() {
        return this.wxProxy.buildWxLoginQrCodeUrl();
    }

    public String queryWxLoginState(String statusToken) {
        return this.redisTemplate.opsForValue().get(statusToken);
    }

    public void handleWxLoginCallback(String code, String state) {
        WxProxy.WxUserInfo wxUserInfo = this.wxProxy.parseWxLoginCallback(code);

        // 根据登录信息反查用户
        UserAuthDO userAuth = this.userAuthDAO.findByOuterId(wxUserInfo.unionId()).orElse(null);
        if (userAuth == null) {
            // sign up
            UserDO user = new UserDO();
            user.setStatus(UserStatusType.ACTIVE);
            user.setNick(wxUserInfo.nick());
            user.setAvatar(wxUserInfo.avatar());
            this.userDAO.saveAndFlush(user);
            log.info("user created: {}", user.getId());

            // 设置 auth
            userAuth = new UserAuthDO();
            userAuth.setUserId(user.getId());
            userAuth.setProvider(UserAuthProviderType.WECHAT);
            userAuth.setOuterId(wxUserInfo.unionId());
            userAuth.setAccessToken(wxUserInfo.accessToken());
            userAuth.setAccessTokenDdl(Instant.now().plusSeconds(wxUserInfo.expiresSeconds()));
            userAuth.setRefreshToken(wxUserInfo.refreshToken());
            this.userAuthDAO.saveAndFlush(userAuth);
            log.info("user wx auth associated: {} {}", user.getId(), wxUserInfo.unionId());

            // 设置 quota
            UserTokenQuotaDO userTokenQuota = new UserTokenQuotaDO();
            userTokenQuota.setUserId(user.getId());
            userTokenQuota.setPeriodStart(LocalDate.now().atStartOfDay().atZone(this.appTimeZone).toInstant());
            userTokenQuota.setPeriodEnd(LocalDate.now().plusYears(1).atStartOfDay().atZone(this.appTimeZone).toInstant());
            userTokenQuota.setTokenQuota(DEFAULT_USER_TOKEN_QUOTA);
            userTokenQuota.setTokenUsed(0);
            this.userTokenQuotaDAO.saveAndFlush(userTokenQuota);
            log.info("user init token granted: {} {}", user.getId(), DEFAULT_USER_TOKEN_QUOTA);
        }

        // sign in
        this.redisTemplate.opsForValue().set(state, userAuth.getUserId(), 30, java.util.concurrent.TimeUnit.MINUTES);
    }

    public String getUserIdByInviteCode(String inviteCode) {
        UserDO user = this.userDAO.findByInviteCode(inviteCode).orElseThrow(() -> new YiReadException(ErrCodes.USER_INVITE_CODE_NOT_EXIST, inviteCode));

        if (user.getStatus() != UserStatusType.ACTIVE) {
            throw new YiReadException(ErrCodes.USER_STATUS_NOT_ACTIVE);
        }

        return user.getId();
    }

    public UserInfo getUserInfo(String userId) {
        UserDO user = this.userDAO.findById(userId).orElseThrow(() -> new YiReadException(ErrCodes.USER_NOT_EXIST, userId));
        return new UserInfo(
                user.getNick(),
                user.getAvatar(),
                this.getUserCurrentTokenQuota(userId)
        );
    }

    public UserCurrentTokenQuota getUserCurrentTokenQuota(String userId) {
        return this.userTokenQuotaDAO.findByUserIdAndPeriod(userId, Instant.now())
                .map(quotaDO -> new UserCurrentTokenQuota(
                        quotaDO.getUserId(),
                        quotaDO.getTokenQuota(),
                        quotaDO.getTokenUsed(),
                        Math.max(quotaDO.getTokenQuota() - quotaDO.getTokenUsed(), 0)
                ))
                .orElseThrow(() -> new YiReadException(ErrCodes.USER_TOKEN_QUOTA_NOT_FOUND, userId, Instant.now()));
    }

    public void checkUserTokenQuota(String userId) {
        UserCurrentTokenQuota quota = this.getUserCurrentTokenQuota(userId);

        if (quota.tokenUsed >= quota.tokenQuota) {
            // 一期去掉这个逻辑
            // throw new YiReadException(ErrCodes.USER_TOKEN_QUOTA_EXCEED);
        }
    }

    public void decreaseUserToken(String userId, int tokenCount) {
        UserTokenQuotaDO quotaDO = this.userTokenQuotaDAO.findByUserIdAndPeriod(userId, Instant.now())
                .orElseThrow(() -> new YiReadException(ErrCodes.USER_TOKEN_QUOTA_NOT_FOUND, userId, Instant.now()));

        quotaDO.setTokenUsed(quotaDO.getTokenUsed() + tokenCount);
        this.userTokenQuotaDAO.saveAndFlush(quotaDO);
    }

    public record UserInfo(
            String nick,
            String avatar,
            UserCurrentTokenQuota quota
    ) {
    }

    public record UserCurrentTokenQuota(
            String userId,
            int tokenQuota,
            int tokenUsed,
            int tokenRemaining) {
    }
}
