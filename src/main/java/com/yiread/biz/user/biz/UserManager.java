package com.yiread.biz.user.biz;

import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.YiReadException;
import com.yiread.biz.friend.dao.FriendRelationDAO;
import com.yiread.biz.friend.domain.FriendRelationDO;
import com.yiread.biz.user.dao.UserAuthDAO;
import com.yiread.biz.user.dao.UserDAO;
import com.yiread.biz.user.dao.UserStudyDailyDAO;
import com.yiread.biz.user.dao.UserTokenQuotaDAO;
import com.yiread.biz.user.domain.*;
import com.yiread.infra.presence.UserPresenceCache;
import com.yiread.infra.wechat.WxProxy;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Component
public class UserManager {
    //    private static final Map<String /* token */, String /* userId */> wxLoginStatusMap = new HashMap<>();
    private static final int DEFAULT_USER_TOKEN_QUOTA = 1000000;

    private final UserDAO userDAO;
    private final UserTokenQuotaDAO userTokenQuotaDAO;
    private final UserAuthDAO userAuthDAO;
    private final StringRedisTemplate redisTemplate;
    private final UserStudyDailyDAO userStudyDailyDAO;
    private final FriendRelationDAO friendRelationDAO;
    private final UserPresenceCache userPresenceCache;
    private final WxProxy wxProxy;
    private final ZoneId appTimeZone;
    private final long maxHeartbeatDeltaSeconds;

    public UserManager(
            UserDAO userDAO,
            UserTokenQuotaDAO userTokenQuotaDAO,
            UserAuthDAO userAuthDAO,
            StringRedisTemplate redisTemplate,
            UserStudyDailyDAO userStudyDailyDAO,
            FriendRelationDAO friendRelationDAO,
            UserPresenceCache userPresenceCache,
            WxProxy wxProxy,
            @Value("${app.timezone}") ZoneId appTimeZone,
            @Value("${user.presence.max-heartbeat-delta-seconds:30}") long maxHeartbeatDeltaSeconds
    ) {
        this.userDAO = userDAO;
        this.userTokenQuotaDAO = userTokenQuotaDAO;
        this.userAuthDAO = userAuthDAO;
        this.redisTemplate = redisTemplate;
        this.userStudyDailyDAO = userStudyDailyDAO;
        this.friendRelationDAO = friendRelationDAO;
        this.userPresenceCache = userPresenceCache;
        this.wxProxy = wxProxy;
        this.appTimeZone = appTimeZone;
        this.maxHeartbeatDeltaSeconds = maxHeartbeatDeltaSeconds;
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

    // ── 在线心跳 ──────────────────────────────────────────────────────────────

    @Transactional
    public HeartbeatResult heartbeat(String userId, long clientTs, String sessionId, long seq, boolean active) {
        this.getActiveUserOrThrow(userId);

        // 读 Redis 上一次心跳
        UserPresenceCache.PresenceData prev = this.userPresenceCache.get(userId);

        long addSeconds = this.calcAddSeconds(prev, clientTs, sessionId, seq, active);
        if (addSeconds > 0) {
            // 累计当日学习时长
            LocalDate today = LocalDate.now(this.appTimeZone);
            UserStudyDailyDO daily = this.userStudyDailyDAO.findByUserIdAndStudyDate(userId, today).orElse(null);
            if (daily == null) {
                daily = new UserStudyDailyDO();
                daily.setUserId(userId);
                daily.setStudyDate(today);
                daily.setStudySeconds(addSeconds);
            } else {
                daily.setStudySeconds(daily.getStudySeconds() + addSeconds);
            }
            this.userStudyDailyDAO.saveAndFlush(daily);
        }

        // 写 Redis 并刷新 TTL
        this.userPresenceCache.set(userId, new UserPresenceCache.PresenceData(clientTs, sessionId, seq));

        // 查当前用户所有 daily 记录之和作为 totalStudySeconds
        long totalSeconds = this.sumAllStudySeconds(List.of(userId)).getOrDefault(userId, 0L);
        return new HeartbeatResult(Instant.now(), totalSeconds);
    }

    // ── 在线状态查询 ──────────────────────────────────────────────────────────

    public PresenceSnapshot getPresenceSnapshot(String userId) {
        Map<String, PresenceSnapshot> map = this.getPresenceSnapshots(List.of(userId));
        return map.getOrDefault(userId, PresenceSnapshot.offlineDefault());
    }

    public Map<String, PresenceSnapshot> getPresenceSnapshots(List<String> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }

        List<String> dedupedIds = userIds.stream().distinct().toList();

        // 批量查 Redis 在线状态
        Map<String, Boolean> onlineMap = this.userPresenceCache.getOnlineStatus(dedupedIds);
        // 批量查总学习时长（daily 表全量 SUM）
        Map<String, Long> totalMap = this.sumAllStudySeconds(dedupedIds);

        Map<String, PresenceSnapshot> result = new HashMap<>();
        for (String uid : dedupedIds) {
            boolean online = Boolean.TRUE.equals(onlineMap.get(uid));
            long totalSeconds = totalMap.getOrDefault(uid, 0L);
            // Redis 不存储离线时长，offlineSeconds 始终返回 0
            result.put(uid, new PresenceSnapshot(online, 0L, totalSeconds));
        }
        return result;
    }

    // ── 学习时长排行榜 ────────────────────────────────────────────────────────

    public List<LeaderboardItem> getStudyLeaderboard(String userId, String period) {
        // 获取好友 ID 列表（含自己）
        List<FriendRelationDO> relations = this.friendRelationDAO
                .findAllByUserAIdOrUserBIdOrderByIdDesc(userId, userId);
        List<String> allIds = new ArrayList<>();
        for (FriendRelationDO r : relations) {
            allIds.add(r.getUserAId().equals(userId) ? r.getUserBId() : r.getUserAId());
        }
        allIds.add(userId);

        // 按 period 查学习秒数
        Map<String, Long> secondsMap;
        if ("total".equals(period)) {
            secondsMap = this.sumAllStudySeconds(allIds);
        } else {
            LocalDate startDate = switch (period) {
                case "day"   -> LocalDate.now(this.appTimeZone);
                case "day3"  -> LocalDate.now(this.appTimeZone).minusDays(2);
                case "week"  -> LocalDate.now(this.appTimeZone).minusDays(6);
                case "month" -> LocalDate.now(this.appTimeZone).minusDays(29);
                default -> throw new YiReadException(ErrCodes.ILLEGAL_ARGUMENT, "invalid period: " + period);
            };
            secondsMap = new HashMap<>();
            for (Object[] row : this.userStudyDailyDAO.sumStudySecondsSince(allIds, startDate)) {
                secondsMap.put((String) row[0], ((Number) row[1]).longValue());
            }
        }

        // 批量查在线状态和用户信息
        Map<String, PresenceSnapshot> presenceMap = this.getPresenceSnapshots(allIds);
        Map<String, UserDO> userMap = this.userDAO.findAllByIdIn(allIds).stream()
                .collect(Collectors.toMap(UserDO::getId, u -> u));

        return allIds.stream()
                .map(uid -> {
                    UserDO u = userMap.get(uid);
                    if (u == null) return null;
                    long seconds = secondsMap.getOrDefault(uid, 0L);
                    boolean online = presenceMap.getOrDefault(uid, PresenceSnapshot.offlineDefault()).online();
                    return new LeaderboardItem(uid, u.getNick(), u.getAvatar(), seconds, online, uid.equals(userId));
                })
                .filter(Objects::nonNull)
                .sorted(Comparator.comparingLong(LeaderboardItem::studySeconds).reversed())
                .collect(Collectors.toList());
    }

    // ── 私有方法 ──────────────────────────────────────────────────────────────

    private long calcAddSeconds(UserPresenceCache.PresenceData prev, long clientTs, String sessionId, long seq, boolean active) {
        if (!active) return 0;
        if (sessionId == null || sessionId.isBlank()) return 0;
        if (prev == null) return 0;

        boolean sameSession = sessionId.equals(prev.sessionId());
        if (sameSession && seq <= prev.seq()) return 0;
        if (clientTs <= 0 || prev.clientTs() <= 0 || clientTs <= prev.clientTs()) return 0;

        long deltaSeconds = (clientTs - prev.clientTs()) / 1000;
        if (deltaSeconds <= 0) return 0;
        return Math.min(deltaSeconds, this.maxHeartbeatDeltaSeconds);
    }

    private Map<String, Long> sumAllStudySeconds(List<String> userIds) {
        Map<String, Long> result = new HashMap<>();
        for (Object[] row : this.userStudyDailyDAO.sumAllStudySeconds(userIds)) {
            result.put((String) row[0], ((Number) row[1]).longValue());
        }
        return result;
    }

    private UserDO getActiveUserOrThrow(String userId) {
        UserDO user = this.userDAO.findById(userId)
                .orElseThrow(() -> new YiReadException(ErrCodes.USER_NOT_EXIST, userId));
        if (user.getStatus() != UserStatusType.ACTIVE) {
            throw new YiReadException(ErrCodes.USER_STATUS_NOT_ACTIVE);
        }
        return user;
    }

    // ── Records ──────────────────────────────────────────────────────────────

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

    public record HeartbeatResult(
            Instant serverTime,
            long totalStudySeconds
    ) {}

    public record PresenceSnapshot(
            boolean online,
            long offlineSeconds,
            long totalStudySeconds
    ) {
        public static PresenceSnapshot offlineDefault() {
            return new PresenceSnapshot(false, 0, 0);
        }

        public static PresenceSnapshot offlineDefault(long totalStudySeconds) {
            return new PresenceSnapshot(false, 0, totalStudySeconds);
        }
    }

    public record LeaderboardItem(
            String userId,
            String nick,
            String avatar,
            long studySeconds,
            boolean online,
            boolean isSelf
    ) {}
}
