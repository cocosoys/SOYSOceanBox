package soys.soysoceanbox.lottery;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.WeekFields;
import java.util.List;
import java.util.Random;

/**
 * 抽奖相关的纯计算逻辑，集中在此便于单元测试，不依赖 Bukkit。
 *
 * <p><b>时区</b>：每日 / 每周重置边界不再隐式依赖 JVM 默认时区，而是由
 * {@link #setZone(ZoneId)} 注入（来源 config.yml 的 {@code general.timezone}）。
 * 未注入时回退 {@link ZoneId#systemDefault()}，行为与旧版一致。</p>
 */
public final class LotteryMath {

    /** 周期计算使用的时区；默认取 JVM 时区，可由 config.yml 覆盖。 */
    private static volatile ZoneId zone = ZoneId.systemDefault();

    /** ISO 周定义（周一为首日、首周至少 4 天），与注释语义一致。 */
    private static final WeekFields ISO_WEEK = WeekFields.ISO;

    private LotteryMath() {
    }

    /**
     * 注入周期计算时区。传 null 表示回退 JVM 默认时区。
     */
    public static void setZone(ZoneId zone) {
        LotteryMath.zone = zone == null ? ZoneId.systemDefault() : zone;
    }

    public static ZoneId getZone() {
        return zone;
    }

    /**
     * 依据权重随机抽中一个奖项；奖池为空或总权重 &lt;= 0 时返回 null。
     *
     * @param pool    奖池（其中 weight &gt; 0 才参与）
     * @param random  随机数源（便于测试注入固定序列）
     */
    public static RewardDef roll(List<RewardDef> pool, Random random) {
        if (pool == null || pool.isEmpty()) {
            return null;
        }
        int total = 0;
        for (RewardDef def : pool) {
            total += Math.max(0, def.getWeight());
        }
        if (total <= 0) {
            return null;
        }
        int roll = random.nextInt(total);
        int cursor = 0;
        for (RewardDef def : pool) {
            cursor += Math.max(0, def.getWeight());
            if (roll < cursor) {
                return def;
            }
        }
        return pool.get(pool.size() - 1);
    }

    /**
     * 当日日期键（按配置时区），例如 {@code 2026-08-11}。用于每日上限判定。
     */
    public static String dailyKey() {
        return LocalDate.now(zone).toString();
    }

    /**
     * 当周键（按配置时区，ISO 周，例如 {@code 2026-W33}）。用于每周上限判定。
     *
     * <p>ISO 周跨年时会归属到相邻年份（如 2027-01-01 可能属于 2026-W53），
     * 因此年份取 ISO 的 <b>week-based year</b> 而非日历年，避免出现 {@code 2027-W53} 这类错键。</p>
     */
    public static String weeklyKey() {
        LocalDate now = LocalDate.now(zone);
        int week = now.get(ISO_WEEK.weekOfWeekBasedYear());
        int year = now.get(ISO_WEEK.weekBasedYear());
        // 保持既有键格式（不补零），避免升级瞬间把 1~9 周的玩家计数判成跨周
        return year + "-W" + week;
    }

    /**
     * 判断是否需要按日期键重置计数器（key 变化即代表跨日）。
     */
    public static boolean isNewDailyCycle(String lastKey, String currentKey) {
        return lastKey == null || !lastKey.equals(currentKey);
    }

    /**
     * 判断是否需要按周键重置计数器（key 变化即代表跨周）。
     */
    public static boolean isNewWeeklyCycle(String lastKey, String currentKey) {
        return lastKey == null || !lastKey.equals(currentKey);
    }

    /**
     * 计算距下一个自然日 0 点（按配置时区）的毫秒数。用于每日上限返回给玩家提示。
     */
    public static long millisUntilNextDay() {
        ZonedDateTime now = ZonedDateTime.now(zone);
        ZonedDateTime next = now.toLocalDate().plusDays(1).atStartOfDay(zone);
        return next.toInstant().toEpochMilli() - now.toInstant().toEpochMilli();
    }
}
