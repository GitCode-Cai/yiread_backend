package com.yiread.biz.user.biz;

import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.YiReadException;
import com.yiread.biz.friend.dao.FriendRelationDAO;
import com.yiread.biz.friend.domain.FriendRelationDO;
import com.yiread.biz.user.dao.UserAuthDAO;
import com.yiread.biz.user.dao.UserDAO;
import com.yiread.biz.user.dao.UserStudyDailyDAO;
import com.yiread.biz.user.dao.UserStudyVisibilityDAO;
import com.yiread.biz.user.dao.UserTokenQuotaDAO;
import com.yiread.biz.user.domain.*;
import com.yiread.infra.presence.UserPresenceCache;
import com.yiread.infra.wechat.WxProxy;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Component
public class UserManager {
    //    private static final Map<String /* token */, String /* userId */> wxLoginStatusMap = new HashMap<>();
    private static final int DEFAULT_USER_TOKEN_QUOTA = 1000000;
    private static final String PERIOD_LAST_24H = "last_24h";
    private static final String PERIOD_LAST_3D = "last_3d";
    private static final String PERIOD_LAST_7D = "last_7d";
    private static final String PERIOD_LAST_30D = "last_30d";
    private static final String PERIOD_TOTAL = "total";
    private static final List<String> PERIODS = List.of(
            PERIOD_LAST_24H, PERIOD_LAST_3D, PERIOD_LAST_7D, PERIOD_LAST_30D, PERIOD_TOTAL);
    private static final long HIDE_COOLDOWN_HOURS = 24;

    private final UserDAO userDAO;
    private final UserTokenQuotaDAO userTokenQuotaDAO;
    private final UserAuthDAO userAuthDAO;
    private final StringRedisTemplate redisTemplate;
    private final UserStudyDailyDAO userStudyDailyDAO;
    private final UserStudyVisibilityDAO userStudyVisibilityDAO;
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
            UserStudyVisibilityDAO userStudyVisibilityDAO,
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
        this.userStudyVisibilityDAO = userStudyVisibilityDAO;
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
            LocalDate today = LocalDate.now();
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
        // 更新最后在线时间（用于离线时长计算）
        this.userPresenceCache.setLastSeenAt(userId, LocalDateTime.now().atZone(ZoneId.systemDefault()).toEpochSecond());

        return new HeartbeatResult(Instant.now());
    }

    // ── 在线状态查询 ──────────────────────────────────────────────────────────

    /**
     * 批量查询好友的学习统计与可见性，供好友列表展示。
     * 私密周期（visible=false）的 minutes 字段返回 null，不暴露实际数据。
     */
    public Map<String, FriendStudyInfo> getFriendStudyInfoBatch(List<String> friendIds) {
        if (friendIds == null || friendIds.isEmpty()) {
            return Map.of();
        }
        LocalDate today = LocalDateTime.now().toLocalDate();

        // 批量加载可见性（不存在的记录视为公开）
        Map<String, Map<String, VisibilityState>> visibilityStates = this.loadVisibilityStatesFromDb(friendIds);

        // 五个周期统一批量查询
        Map<String, Long> s24h   = this.sumStudySecondsSince(friendIds, today);
        Map<String, Long> s3d    = this.sumStudySecondsSince(friendIds, today.minusDays(2));
        Map<String, Long> s7d    = this.sumStudySecondsSince(friendIds, today.minusDays(6));
        Map<String, Long> s30d   = this.sumStudySecondsSince(friendIds, today.minusDays(29));
        Map<String, Long> stotal = this.sumAllStudySeconds(friendIds);

        Map<String, FriendStudyInfo> result = new HashMap<>();
        for (String friendId : friendIds) {
            Map<String, VisibilityState> vis = visibilityStates.getOrDefault(friendId, this.defaultVisibilityStateMap());

            boolean pub24h  = vis.getOrDefault(PERIOD_LAST_24H,  VisibilityState.defaultVisible()).visible();
            boolean pub3d   = vis.getOrDefault(PERIOD_LAST_3D,   VisibilityState.defaultVisible()).visible();
            boolean pub7d   = vis.getOrDefault(PERIOD_LAST_7D,   VisibilityState.defaultVisible()).visible();
            boolean pub30d  = vis.getOrDefault(PERIOD_LAST_30D,  VisibilityState.defaultVisible()).visible();
            boolean pubTotal = vis.getOrDefault(PERIOD_TOTAL,    VisibilityState.defaultVisible()).visible();

            result.put(friendId, new FriendStudyInfo(
                    pub24h   ? this.toMinutes(s24h.getOrDefault(friendId, 0L))   : null,
                    pub24h,
                    pub3d    ? this.toMinutes(s3d.getOrDefault(friendId, 0L))    : null,
                    pub3d,
                    pub7d    ? this.toMinutes(s7d.getOrDefault(friendId, 0L))    : null,
                    pub7d,
                    pub30d   ? this.toMinutes(s30d.getOrDefault(friendId, 0L))   : null,
                    pub30d,
                    pubTotal ? this.toMinutes(stotal.getOrDefault(friendId, 0L)) : null,
                    pubTotal
            ));
        }
        return result;
    }

    public PresenceSnapshot getPresenceSnapshot(String userId) {
        Map<String, PresenceSnapshot> map = this.getPresenceSnapshots(List.of(userId));
        return map.getOrDefault(userId, PresenceSnapshot.offlineDefault());
    }

    public Map<String, PresenceSnapshot> getPresenceSnapshots(List<String> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }

        List<String> dedupedIds = userIds.stream().distinct().toList();

        // 批量查 Redis 在线状态与最后在线时间
        Map<String, Boolean> onlineMap = this.userPresenceCache.getOnlineStatus(dedupedIds);
        Map<String, Long> lastSeenMap = this.userPresenceCache.getLastSeenAtBatch(dedupedIds);

        Map<String, PresenceSnapshot> result = new HashMap<>();
        for (String uid : dedupedIds) {
            boolean online = Boolean.TRUE.equals(onlineMap.get(uid));
            Long lastSeenEpochSeconds = lastSeenMap.get(uid);
            Instant lastSeenAt = lastSeenEpochSeconds != null ? Instant.ofEpochSecond(lastSeenEpochSeconds) : null;
            result.put(uid, new PresenceSnapshot(online, lastSeenAt));
        }
        return result;
    }

    // ── 排行榜可见性 ──────────────────────────────────────────────────────────

    @Transactional
    public void updateLeaderboardVisibility(String userId, String period, boolean isPublic) {
        this.getActiveUserOrThrow(userId);
        if (!PERIODS.contains(period)) {
            throw new YiReadException(ErrCodes.ILLEGAL_ARGUMENT, "period: " + period);
        }
        this.saveVisibilityStateToDb(userId, period, isPublic);
    }

    // ── 学习时长排行榜 ────────────────────────────────────────────────────────

    /**
     * 查询学习时长排行榜（一次返回日榜/3日榜/7日榜/30日榜/总榜）。
     */
    public StudyLeaderboardResult getStudyLeaderboard(String userId) {
        this.getActiveUserOrThrow(userId);
        LocalDateTime now = LocalDateTime.now(this.appTimeZone);
        List<String> allIds = this.getFriendAndSelfIds(userId);
        // 从数据库读取所有人的学习时长是否展示
        Map<String, Map<String, VisibilityState>> visibilityStates = this.loadVisibilityStatesFromDb(allIds);
        // 个人学习时长是否展示
        LeaderboardPermissions permissions = this.buildPermissions(userId, visibilityStates);

        // 按窗口统计所有人的学习时长
        Map<String, Map<String, Long>> secondsByPeriod = new HashMap<>();
        LocalDate today = now.toLocalDate();
        secondsByPeriod.put(PERIOD_LAST_24H, this.sumStudySecondsSince(allIds, today));
        secondsByPeriod.put(PERIOD_LAST_3D, this.sumStudySecondsSince(allIds, today.minusDays(2)));
        secondsByPeriod.put(PERIOD_LAST_7D, this.sumStudySecondsSince(allIds, today.minusDays(6)));
        secondsByPeriod.put(PERIOD_LAST_30D, this.sumStudySecondsSince(allIds, today.minusDays(29)));
        secondsByPeriod.put(PERIOD_TOTAL, this.sumAllStudySeconds(allIds));

        // 自己的学习时长
        LeaderboardStats stats = new LeaderboardStats(
                this.toMinutes(secondsByPeriod.get(PERIOD_LAST_24H).getOrDefault(userId, 0L)),
                this.toMinutes(secondsByPeriod.get(PERIOD_LAST_3D).getOrDefault(userId, 0L)),
                this.toMinutes(secondsByPeriod.get(PERIOD_LAST_7D).getOrDefault(userId, 0L)),
                this.toMinutes(secondsByPeriod.get(PERIOD_LAST_30D).getOrDefault(userId, 0L)),
                this.toMinutes(secondsByPeriod.get(PERIOD_TOTAL).getOrDefault(userId, 0L))
        );

        // 构建时长排行榜
        Map<String, UserDO> userMap = this.userDAO.findAllByIdIn(allIds).stream()
                .collect(Collectors.toMap(UserDO::getId, u -> u));
        LeaderboardRankings rankings = new LeaderboardRankings(
                this.buildRankingEntries(PERIOD_LAST_24H, permissions.last24hCanView(), allIds, userMap, visibilityStates, secondsByPeriod),
                this.buildRankingEntries(PERIOD_LAST_3D, permissions.last3dCanView(), allIds, userMap, visibilityStates, secondsByPeriod),
                this.buildRankingEntries(PERIOD_LAST_7D, permissions.last7dCanView(), allIds, userMap, visibilityStates, secondsByPeriod),
                this.buildRankingEntries(PERIOD_LAST_30D, permissions.last30dCanView(), allIds, userMap, visibilityStates, secondsByPeriod),
                this.buildRankingEntries(PERIOD_TOTAL, permissions.totalCanView(), allIds, userMap, visibilityStates, secondsByPeriod)
        );

        return new StudyLeaderboardResult(stats, rankings, permissions, now);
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

    /**
     * 统计用户集合的总学习秒数（全量累计）。
     */
    private Map<String, Long> sumAllStudySeconds(List<String> userIds) {
        Map<String, Long> result = new HashMap<>();
        for (Object[] row : this.userStudyDailyDAO.sumAllStudySeconds(userIds)) {
            result.put((String) row[0], ((Number) row[1]).longValue());
        }
        return result;
    }

    /**
     * 统计用户集合从 startDate（含）起的累计学习秒数。
     */
    private Map<String, Long> sumStudySecondsSince(List<String> userIds, LocalDate startDate) {
        Map<String, Long> result = new HashMap<>();
        for (Object[] row : this.userStudyDailyDAO.sumStudySecondsSince(userIds, startDate)) {
            result.put((String) row[0], ((Number) row[1]).longValue());
        }
        return result;
    }

    /**
     * 获取排行榜参与用户：好友 + 自己。
     */
    private List<String> getFriendAndSelfIds(String userId) {
        List<FriendRelationDO> relations = this.friendRelationDAO.findAllByUserAIdOrUserBIdOrderByIdDesc(userId, userId);

        LinkedHashSet<String> ids = new LinkedHashSet<>();
        for (FriendRelationDO r : relations) {
            ids.add(r.getUserAId().equals(userId) ? r.getUserBId() : r.getUserAId());
        }
        ids.add(userId);
        return new ArrayList<>(ids);
    }

    /**
     * 构建单个周期的完整榜单。
     */
    private List<LeaderboardEntry> buildRankingEntries(
            String period,
            boolean canView,
            List<String> allIds,
            Map<String, UserDO> userMap,
            Map<String, Map<String, VisibilityState>> visibilityStates,
            Map<String, Map<String, Long>> secondsByPeriod
    ) {
        if (!canView) {
            return List.of();
        }
        Map<String, Long> secondsMap = secondsByPeriod.getOrDefault(period, Map.of());

        List<RankCandidate> sorted = allIds.stream()
                .map(uid -> {
                    UserDO user = userMap.get(uid);
                    if (user == null) return null;
                    VisibilityState state = visibilityStates
                            .getOrDefault(uid, Map.of())
                            .getOrDefault(period, VisibilityState.defaultVisible());
                    if (!state.visible()) return null;
                    long minutes = this.toMinutes(secondsMap.getOrDefault(uid, 0L));
                    return new RankCandidate(uid, user.getNick(), user.getAvatar(), minutes);
                })
                .filter(Objects::nonNull)
                .sorted(Comparator
                        .comparingLong(RankCandidate::minutes).reversed()
                        .thenComparing(RankCandidate::userId))
                .toList();

        List<LeaderboardEntry> entries = new ArrayList<>(sorted.size());
        for (int i = 0; i < sorted.size(); i++) {
            RankCandidate c = sorted.get(i);
            entries.add(new LeaderboardEntry(c.avatar(), c.name(), c.minutes(), i + 1));
        }
        return entries;
    }

    /**
     * 秒转分钟，向下取整。
     */
    private long toMinutes(long seconds) {
        return Math.max(seconds, 0) / 60;
    }

    /**
     * 计算当前用户各周期是否可查看榜单。
     */
    private LeaderboardPermissions buildPermissions(String userId, Map<String, Map<String, VisibilityState>> visibilityStates) {
        Map<String, VisibilityState> myVisibility = visibilityStates.getOrDefault(userId, this.defaultVisibilityStateMap());
        VisibilityState v24h  = myVisibility.getOrDefault(PERIOD_LAST_24H,  VisibilityState.defaultVisible());
        VisibilityState v3d   = myVisibility.getOrDefault(PERIOD_LAST_3D,   VisibilityState.defaultVisible());
        VisibilityState v7d   = myVisibility.getOrDefault(PERIOD_LAST_7D,   VisibilityState.defaultVisible());
        VisibilityState v30d  = myVisibility.getOrDefault(PERIOD_LAST_30D,  VisibilityState.defaultVisible());
        VisibilityState total = myVisibility.getOrDefault(PERIOD_TOTAL,     VisibilityState.defaultVisible());
        return new LeaderboardPermissions(
                v24h.visible(),  v24h.canHide(),
                v3d.visible(),   v3d.canHide(),
                v7d.visible(),   v7d.canHide(),
                v30d.visible(),  v30d.canHide(),
                total.visible(), total.canHide()
        );
    }

    /**
     * 批量从 DB 读取可见性；缺省为公开。
     */
    private Map<String, Map<String, VisibilityState>> loadVisibilityStatesFromDb(List<String> userIds) {
        // 构建默认集
        Map<String, Map<String, VisibilityState>> result = new HashMap<>();
        for (String userId : userIds) {
            result.put(userId, this.defaultVisibilityStateMap());
        }

        // 读数据库
        List<UserStudyVisibilityDO> rows = this.userStudyVisibilityDAO.findAllByUserIdInAndStatScopeIn(userIds, PERIODS);
        // 用数据库覆盖默认集
        LocalDateTime now = LocalDateTime.now();
        for (UserStudyVisibilityDO row : rows) {
            // 当前公开且记录过公开时间时，检查冷却期是否已过
            boolean canHide = true;
            if (row.isPublic() && row.getTimeSetPublic() != null) {
                long elapsedMinutes = Duration.between(row.getTimeSetPublic(), now).toMinutes();
                canHide = (HIDE_COOLDOWN_HOURS * 60 - elapsedMinutes) <= 0;
            }
            result.computeIfAbsent(row.getUserId(), k -> this.defaultVisibilityStateMap())
                    .put(row.getStatScope(), new VisibilityState(row.isPublic(), canHide));
        }
        return result;
    }

    /**
     * 构造默认可见性映射（全部公开）。
     */
    private Map<String, VisibilityState> defaultVisibilityStateMap() {
        Map<String, VisibilityState> map = new HashMap<>();
        for (String period : PERIODS) {
            map.put(period, VisibilityState.defaultVisible());
        }
        return map;
    }

    /**
     * 写入或更新单条可见性记录。
     * 公开→隐藏时：若上次设为公开距今不足 24 小时则拒绝（timeSetPublic==null 视为初始状态，直接允许）。
     * 隐藏→公开时：无限制，同时记录 timeSetPublic。
     */
    private void saveVisibilityStateToDb(String userId, String statScope, boolean isPublic) {
        UserStudyVisibilityDO row = this.userStudyVisibilityDAO
                .findByUserIdAndStatScope(userId, statScope)
                .orElseGet(() -> {
                    UserStudyVisibilityDO newRow = new UserStudyVisibilityDO();
                    newRow.setUserId(userId);
                    newRow.setStatScope(statScope);
                    return newRow;
                });
        LocalDateTime now = LocalDateTime.now();
        // 公开转隐藏时,并且之前有过公开时间的记录
        if (!isPublic && row.isPublic() && row.getTimeSetPublic() != null) {
            long elapsedMinutes = Duration.between(row.getTimeSetPublic(), now).toMinutes();
            long remainingMinutes = HIDE_COOLDOWN_HOURS * 60 - elapsedMinutes;
            if (remainingMinutes > 0) {
                throw new YiReadException(ErrCodes.VISIBILITY_HIDE_COOLDOWN_NOT_ELAPSED, remainingMinutes);
            }
        }
        // 仅在"已存在的隐藏记录"切换回公开时记录时间，新建记录或重复确认公开不记录
        if (isPublic && row.getId() != null && !row.isPublic()) {
            row.setTimeSetPublic(now);
        }
        row.setPublic(isPublic);
        this.userStudyVisibilityDAO.saveAndFlush(row);
    }

    public Map<String, UserDO> getUserMapByIds(List<String> ids) {
        return this.userDAO.findAllByIdIn(ids).stream()
                .collect(Collectors.toMap(UserDO::getId, u -> u));
    }

    private void getActiveUserOrThrow(String userId) {
        UserDO user = this.userDAO.findById(userId)
                .orElseThrow(() -> new YiReadException(ErrCodes.USER_NOT_EXIST, userId));
        if (user.getStatus() != UserStatusType.ACTIVE) {
            throw new YiReadException(ErrCodes.USER_STATUS_NOT_ACTIVE);
        }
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
            Instant serverTime
    ) {
    }

    public record PresenceSnapshot(
            boolean online,
            // 最后一次在线时间；用户从未心跳过时为 null
            Instant lastSeenAt
    ) {
        public static PresenceSnapshot offlineDefault() {
            return new PresenceSnapshot(false, null);
        }
    }

    public record StudyLeaderboardResult(
            LeaderboardStats stats,
            LeaderboardRankings rankings,
            LeaderboardPermissions permissions,
            LocalDateTime updatedAt
    ) {
    }

    public record LeaderboardStats(
            long last24hMinutes,
            long last3dMinutes,
            long last7dMinutes,
            long last30dMinutes,
            long totalMinutes
    ) {
    }

    public record LeaderboardRankings(
            List<LeaderboardEntry> last24h,
            List<LeaderboardEntry> last3d,
            List<LeaderboardEntry> last7d,
            List<LeaderboardEntry> last30d,
            List<LeaderboardEntry> total
    ) {
    }

    public record LeaderboardPermissions(
            boolean last24hCanView,  boolean last24hCanHide,
            boolean last3dCanView,   boolean last3dCanHide,
            boolean last7dCanView,   boolean last7dCanHide,
            boolean last30dCanView,  boolean last30dCanHide,
            boolean totalCanView,    boolean totalCanHide
    ) {
    }

    public record LeaderboardEntry(
            String userAvatar,
            String name,
            long minutes,
            int rank
    ) {
    }

    private record VisibilityState(
            boolean visible,
            boolean canHide
    ) {
        private static VisibilityState defaultVisible() {
            return new VisibilityState(true, true);
        }
    }

    private record RankCandidate(
            String userId,
            String name,
            String avatar,
            long minutes
    ) {
    }

    public record FriendStudyInfo(
            Long last24hMinutes,
            boolean last24hPublic,
            Long last3dMinutes,
            boolean last3dPublic,
            Long last7dMinutes,
            boolean last7dPublic,
            Long last30dMinutes,
            boolean last30dPublic,
            Long totalMinutes,
            boolean totalPublic
    ) {
    }
}
