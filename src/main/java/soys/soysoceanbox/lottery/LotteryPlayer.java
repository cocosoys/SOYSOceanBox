package soys.soysoceanbox.lottery;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 单个玩家的抽奖档案，是存储层持久化的领域对象。
 *
 * <p>v7 起每个奖池完全自洽：冷却、当日/当周已抽次数、保底进度
 * 都按奖池各记一份，放在 {@link #getPoolStates()} 里，互不影响。</p>
 *
 * <p>旧版（v6 及以前）存档只有一套全局计数，读档时通过
 * {@link #state(String)} 的兼容分支整体搬进首次访问的那个奖池，
 * 之后不再使用旧字段。新写入一律落在 poolStates。</p>
 *
 * <p>所有写操作均为整体覆盖（upsert），因此修改后只需调用
 * {@code StorageManager.savePlayerAsync} 即可落盘。</p>
 */
public class LotteryPlayer {

    private final UUID uuid;
    private String name;
    private int totalDraws;
    private final List<PendingReward> pending;

    // ============================================================
    //  个人中奖记录（最近 N 条）
    // ============================================================
    private final List<WinRecord> history;

    // ============================================================
    //  多奖池：玩家当前选择的奖池
    // ============================================================
    private String activePool = "";

    // ============================================================
    //  按奖池分账的行为状态（v7 起）
    // ============================================================
    private final Map<String, PoolState> poolStates = new LinkedHashMap<>();

    // ============================================================
    //  旧版（v6 及以前）全局计数：仅用于兼容读档，不再写入新值
    // ============================================================
    private long legacyLastDrawTime;
    private String legacyDailyKey = "";
    private int legacyDailyCount;
    private String legacyWeeklyKey = "";
    private int legacyWeeklyCount;
    private int legacyDrawsSinceBigWin;

    public LotteryPlayer(UUID uuid, String name) {
        this.uuid = uuid;
        this.name = name;
        this.totalDraws = 0;
        this.pending = new ArrayList<>();
        this.history = new ArrayList<>();
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getTotalDraws() {
        return totalDraws;
    }

    public void setTotalDraws(int totalDraws) {
        this.totalDraws = totalDraws;
    }

    public void addDraw() {
        this.totalDraws++;
    }

    public List<PendingReward> getPending() {
        return pending;
    }

    public void addPending(PendingReward reward) {
        pending.add(reward);
    }

    /**
     * 移除指定领取 id 的待领取奖励，返回是否移除成功。
     */
    public boolean removePending(UUID claimId) {
        return pending.removeIf(reward -> claimId.equals(reward.getClaimId()));
    }

    public boolean hasPending() {
        return !pending.isEmpty();
    }

    // ============================================================
    //  个人中奖记录
    // ============================================================

    public List<WinRecord> getHistory() {
        return history;
    }

    /**
     * 追加一条中奖记录，并按 keep 封顶（仅保留最近 keep 条）。
     * keep <= 0 时不封顶（调用方应自行保证 keep > 0 才调用）。
     */
    public void addWin(long time, String pool, String display, int keep) {
        history.add(new WinRecord(time, pool == null ? "" : pool, display == null ? "" : display));
        if (keep > 0 && history.size() > keep) {
            history.subList(0, history.size() - keep).clear();
        }
    }

    // ============================================================
    //  多奖池：当前选中池
    // ============================================================

    public String getActivePool() {
        return activePool;
    }

    public void setActivePool(String activePool) {
        this.activePool = activePool == null ? "" : activePool;
    }

    // ============================================================
    //  按奖池分账状态
    // ============================================================

    /** 全部奖池状态（奖池名 → 状态），供存储层序列化。 */
    public Map<String, PoolState> getPoolStates() {
        return poolStates;
    }

    /**
     * 取某奖池的行为状态，不存在则创建。
     * <p>首次创建时若档案里还带旧版全局计数，则整套搬进这个奖池，
     * 保证升级后的第一次访问不会凭空归零。</p>
     */
    public PoolState state(String pool) {
        String key = pool == null ? "" : pool;
        PoolState s = poolStates.get(key);
        if (s != null) {
            return s;
        }
        s = new PoolState();
        if (poolStates.isEmpty() && hasLegacyState()) {
            s.lastDrawTime = legacyLastDrawTime;
            s.dailyKey = legacyDailyKey == null ? "" : legacyDailyKey;
            s.dailyCount = legacyDailyCount;
            s.weeklyKey = legacyWeeklyKey == null ? "" : legacyWeeklyKey;
            s.weeklyCount = legacyWeeklyCount;
            s.drawsSinceBigWin = legacyDrawsSinceBigWin;
            clearLegacyState();
        }
        poolStates.put(key, s);
        return s;
    }

    /** 该档案是否仍持有旧版全局计数（用于读档兼容判断）。 */
    public boolean hasLegacyState() {
        return legacyLastDrawTime > 0L
                || legacyDailyCount > 0
                || legacyWeeklyCount > 0
                || legacyDrawsSinceBigWin > 0
                || (legacyDailyKey != null && !legacyDailyKey.isEmpty())
                || (legacyWeeklyKey != null && !legacyWeeklyKey.isEmpty());
    }

    /** 清空旧版全局计数（迁移进 poolStates 之后调用）。 */
    public void clearLegacyState() {
        legacyLastDrawTime = 0L;
        legacyDailyKey = "";
        legacyDailyCount = 0;
        legacyWeeklyKey = "";
        legacyWeeklyCount = 0;
        legacyDrawsSinceBigWin = 0;
    }

    // ---- 旧版字段的读写口（存储层反序列化用；新逻辑不调用） ----

    public long getLastDrawTime() {
        return legacyLastDrawTime;
    }

    public void setLastDrawTime(long lastDrawTime) {
        this.legacyLastDrawTime = lastDrawTime;
    }

    public String getDailyKey() {
        return legacyDailyKey;
    }

    public void setDailyKey(String dailyKey) {
        this.legacyDailyKey = dailyKey == null ? "" : dailyKey;
    }

    public int getDailyCount() {
        return legacyDailyCount;
    }

    public void setDailyCount(int dailyCount) {
        this.legacyDailyCount = dailyCount;
    }

    public String getWeeklyKey() {
        return legacyWeeklyKey;
    }

    public void setWeeklyKey(String weeklyKey) {
        this.legacyWeeklyKey = weeklyKey == null ? "" : weeklyKey;
    }

    public int getWeeklyCount() {
        return legacyWeeklyCount;
    }

    public void setWeeklyCount(int weeklyCount) {
        this.legacyWeeklyCount = weeklyCount;
    }

    public int getDrawsSinceBigWin() {
        return legacyDrawsSinceBigWin;
    }

    public void setDrawsSinceBigWin(int drawsSinceBigWin) {
        this.legacyDrawsSinceBigWin = drawsSinceBigWin;
    }

    // ============================================================
    //  单个奖池的行为状态
    // ============================================================

    /**
     * 一个奖池内与该玩家相关的行为状态：
     * 上次抽奖时间（冷却）、当日/当周计数与周期键、保底进度。
     */
    public static class PoolState {
        /** 该池上次抽奖时间戳（毫秒），0 表示从未抽过。 */
        public long lastDrawTime;
        /** 该池当日周期键（yyyy-MM-dd）。 */
        public String dailyKey = "";
        /** 该池当日已抽次数。 */
        public int dailyCount;
        /** 该池当周周期键（yyyy-ww）。 */
        public String weeklyKey = "";
        /** 该池当周已抽次数。 */
        public int weeklyCount;
        /** 该池自上次抽中保底奖项以来的次数。 */
        public int drawsSinceBigWin;

        public PoolState() {
        }
    }

    // ============================================================
    //  池状态的文本编码（YAML 列表与 SQL TEXT 列共用）
    // ============================================================

    private static final String STATE_SEP = "\u0001";

    /**
     * 把单个奖池状态编码为单行文本，便于写入 YAML 列表或 SQL 的 TEXT 列。
     * <pre>
     *   pool ␁ lastDraw ␁ dailyKey ␁ dailyCount ␁ weeklyKey ␁ weeklyCount ␁ drawsSinceBigWin
     * </pre>
     * 用文本而非嵌套 YAML/SQL 列，可避免奖池名里的点号、冒号破坏路径或表结构。
     */
    public static String encodePoolState(String pool, PoolState s) {
        PoolState state = s == null ? new PoolState() : s;
        return (pool == null ? "" : pool) + STATE_SEP
                + state.lastDrawTime + STATE_SEP
                + (state.dailyKey == null ? "" : state.dailyKey) + STATE_SEP
                + state.dailyCount + STATE_SEP
                + (state.weeklyKey == null ? "" : state.weeklyKey) + STATE_SEP
                + state.weeklyCount + STATE_SEP
                + state.drawsSinceBigWin;
    }

    /** 解析 {@link #encodePoolState} 产出的单行文本并写入目标映射。 */
    public static void decodePoolState(String encoded, Map<String, PoolState> target) {
        if (encoded == null || encoded.isEmpty() || target == null) {
            return;
        }
        String[] parts = encoded.split(STATE_SEP, -1);
        if (parts.length < 7 || parts[0].isEmpty()) {
            return;
        }
        PoolState s = new PoolState();
        try {
            s.lastDrawTime = Long.parseLong(parts[1]);
            s.dailyKey = parts[2];
            s.dailyCount = Integer.parseInt(parts[3]);
            s.weeklyKey = parts[4];
            s.weeklyCount = Integer.parseInt(parts[5]);
            s.drawsSinceBigWin = Integer.parseInt(parts[6]);
        } catch (NumberFormatException e) {
            return;
        }
        target.put(parts[0], s);
    }

    // ============================================================
    //  中奖记录条目
    // ============================================================

    /**
     * 一条中奖记录：时间、所属奖池、奖励展示文本。
     * 通过 {@link #encode()} / {@link #decode(String)} 序列化为单行文本，
     * 便于同时写入 YAML 列表与 SQL 的 TEXT 列（以不可见分隔符 \u0001 连接）。
     */
    public static class WinRecord {
        public final long time;
        public final String pool;
        public final String display;

        private static final String SEP = "\u0001";

        public WinRecord(long time, String pool, String display) {
            this.time = time;
            this.pool = pool == null ? "" : pool;
            this.display = display == null ? "" : display;
        }

        public String encode() {
            return time + SEP + pool + SEP + display;
        }

        public static WinRecord decode(String s) {
            if (s == null || s.isEmpty()) {
                return null;
            }
            String[] parts = s.split(SEP, -1);
            if (parts.length < 3) {
                return null;
            }
            long t;
            try {
                t = Long.parseLong(parts[0]);
            } catch (NumberFormatException e) {
                return null;
            }
            return new WinRecord(t, parts[1], parts[2]);
        }
    }
}
