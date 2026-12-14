package soys.soysoceanbox.lottery;

import net.milkbowl.vault.economy.Economy;
import org.black_ixx.playerpoints.PlayerPointsAPI;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import soys.soysoceanbox.SOYSOceanBox;
import soys.soysoceanbox.config.EffectSpec;
import soys.soysoceanbox.config.LotteryConfig;
import soys.soysoceanbox.util.Messages;
import soys.soysoceanbox.util.NbtHelper;
import soys.soysoceanbox.util.Placeholders;
import soys.soysoceanbox.util.Text;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 抽奖核心逻辑。
 * <p>
 * 负责：抽奖冷却、每日/每周上限、消耗校验、按权重（含保底）随机抽取奖项、
 * 把奖励落入「待领取」列表、以及将待领取奖励实际发放给玩家
 * （经济 / 点券 / 物品 / 指令）。支持多奖池切换。
 * </p>
 */
public class LotteryManager {

    private final SOYSOceanBox plugin;
    private final Map<UUID, LotteryPlayer> cache = new ConcurrentHashMap<>();

    private Economy economy;
    private PlayerPointsAPI pointsApi;

    public LotteryManager(SOYSOceanBox plugin) {
        this.plugin = plugin;
    }

    public void setEconomy(Economy economy) {
        this.economy = economy;
    }

    public void setPointsApi(PlayerPointsAPI pointsApi) {
        this.pointsApi = pointsApi;
    }

    public Economy getEconomy() {
        return economy;
    }

    public PlayerPointsAPI getPointsApi() {
        return pointsApi;
    }

    // ================================================================
    //  缓存与持久化
    // ================================================================

    public LotteryPlayer getCached(UUID uuid) {
        return cache.get(uuid);
    }

    /**
     * 取得玩家档案：优先缓存，否则从主存储同步加载；不存在则新建。
     */
    public LotteryPlayer getOrLoad(Player player) {
        LotteryPlayer lp = cache.get(player.getUniqueId());
        if (lp != null) {
            lp.setName(player.getName());
            return lp;
        }
        LotteryPlayer loaded = null;
        try {
            loaded = plugin.getStorageManager().loadPlayer(player.getUniqueId());
        } catch (Exception e) {
            plugin.getLogger().warning("加载玩家 " + player.getName() + " 档案失败: " + e.getMessage());
        }
        if (loaded == null) {
            loaded = new LotteryPlayer(player.getUniqueId(), player.getName());
        } else {
            loaded.setName(player.getName());
        }
        cache.put(player.getUniqueId(), loaded);
        return loaded;
    }

    /**
     * 玩家上线时异步装入缓存，避免首次指令时的同步阻塞。
     */
    public void loadOnJoin(Player player) {
        plugin.getStorageManager().loadPlayerAsync(player.getUniqueId(), loaded -> {
            LotteryPlayer lp = loaded;
            if (lp == null) {
                lp = new LotteryPlayer(player.getUniqueId(), player.getName());
            } else {
                lp.setName(player.getName());
            }
            cache.put(player.getUniqueId(), lp);
        });
    }

    /**
     * 异步保存单个玩家档案。
     */
    public void save(LotteryPlayer player) {
        plugin.getStorageManager().savePlayerAsync(player);
    }

    /**
     * 关服时同步保存全部缓存（阻塞）。
     */
    public void saveAllBlocking() {
        if (cache.isEmpty()) {
            return;
        }
        plugin.getStorageManager().savePlayersBlocking(cache.values());
    }

    public void clearCache() {
        cache.clear();
    }

    /**
     * 从内存缓存中移除指定玩家（删除档案或重新加载前调用）。
     */
    public void forget(UUID uuid) {
        cache.remove(uuid);
    }

    // ================================================================
    //  抽奖
    // ================================================================

    public enum DrawStatus {
        OK,
        COOLDOWN,
        NO_MONEY,
        NO_POINTS,
        NO_VAULT,
        NO_PLAYERPOINTS,
        DAILY_LIMIT,
        WEEKLY_LIMIT,
        PREREQUISITE,
        NO_POOL,
        ERROR
    }

    public static class DrawResult {
        public DrawStatus status;
        public PendingReward reward;
        public long remainMillis;
        /** 前置条件校验失败时携带所需条件对象，供指令层提示。 */
        public LotteryConfig.Requirement requirement;
        /** 该池单次抽奖消耗数量（NO_MONEY / NO_POINTS 时用于提示）。 */
        public double costAmount;
        /** 该池的日/周上限数量（DAILY_LIMIT / WEEKLY_LIMIT 时用于提示）。 */
        public int limit;

        DrawResult(DrawStatus status) {
            this.status = status;
        }
    }

    /**
     * 计算玩家当前实际生效的奖池：优先其选中池，其次默认池，
     * 再退到任意一个处于生效状态的池；全部不可用时返回 null。
     */
    public String resolveEffectivePool(LotteryPlayer lp) {
        LotteryConfig cfg = plugin.getLotteryConfig();
        String preferred = lp == null ? "" : lp.getActivePool();
        if (preferred == null || preferred.isEmpty()) {
            preferred = cfg.getDefaultPoolName();
        }
        List<String> active = cfg.getActivePoolNames();
        if (active.contains(preferred)) {
            return preferred;
        }
        if (active.contains(cfg.getDefaultPoolName())) {
            return cfg.getDefaultPoolName();
        }
        return active.isEmpty() ? null : active.get(0);
    }

    /**
     * 抽奖主流程。v7 起每个奖池完全自洽，顺序固定为：
     * 选池 → 该池规则（冷却 / 条件 / 日限 / 周限）→ 扣费 → 抽取 → 池内保底 → 记账 → 效果。
     * <p>选池与全部校验都在扣费之前完成，池不可用时绝不扣费。</p>
     */
    public DrawResult draw(Player player) {
        LotteryPlayer lp = getOrLoad(player);
        LotteryConfig cfg = plugin.getLotteryConfig();

        // ---- 1. 先选池：不存在 / 关闭 / 不在时间窗 → 直接失败，未扣任何费用 ----
        String pool = resolveEffectivePool(lp);
        if (pool == null) {
            return new DrawResult(DrawStatus.NO_POOL);
        }
        List<RewardDef> rewards = cfg.getRewardPool(pool);
        if (rewards.isEmpty()) {
            return new DrawResult(DrawStatus.NO_POOL);
        }
        LotteryPlayer.PoolState st = lp.state(pool);

        // ---- 2. 冷却（该池独立）----
        int cooldown = cfg.getCooldownSeconds(pool);
        if (cooldown > 0) {
            long elapsed = System.currentTimeMillis() - st.lastDrawTime;
            long need = cooldown * 1000L;
            if (elapsed < need) {
                DrawResult r = new DrawResult(DrawStatus.COOLDOWN);
                r.remainMillis = need - elapsed;
                return r;
            }
        }

        // ---- 3. 抽奖前置条件（该池独立）----
        LotteryConfig.Requirement req = cfg.getDrawRequirement(pool);
        if (req != null) {
            LotteryConfig.Requirement failed = checkRequirement(player, req);
            if (failed != null) {
                DrawResult r = new DrawResult(DrawStatus.PREREQUISITE);
                r.requirement = failed;
                return r;
            }
        }

        // ---- 4. 每日上限（该池独立）----
        if (cfg.isDailyLimitEnabled(pool)) {
            rolloverDaily(st);
            if (st.dailyCount >= cfg.getDailyLimit(pool)) {
                DrawResult r = new DrawResult(DrawStatus.DAILY_LIMIT);
                r.remainMillis = LotteryMath.millisUntilNextDay();
                r.limit = cfg.getDailyLimit(pool);
                return r;
            }
        }

        // ---- 5. 每周上限（该池独立）----
        if (cfg.isWeeklyLimitEnabled(pool)) {
            rolloverWeekly(st);
            if (st.weeklyCount >= cfg.getWeeklyLimit(pool)) {
                DrawResult r = new DrawResult(DrawStatus.WEEKLY_LIMIT);
                r.limit = cfg.getWeeklyLimit(pool);
                return r;
            }
        }

        // ---- 6. 扣费（该池定价；此处池已确认可用，不会白扣）----
        if (cfg.isCostEnabled(pool)) {
            String type = cfg.getCostType(pool);
            double amount = cfg.getCostAmount(pool);
            if ("money".equals(type)) {
                if (economy == null) {
                    return new DrawResult(DrawStatus.NO_VAULT);
                }
                if (!economy.has(player, amount)) {
                    DrawResult r = new DrawResult(DrawStatus.NO_MONEY);
                    r.costAmount = amount;
                    return r;
                }
                economy.withdrawPlayer(player, amount);
            } else {
                if (pointsApi == null) {
                    return new DrawResult(DrawStatus.NO_PLAYERPOINTS);
                }
                int need = (int) Math.floor(amount);
                if (pointsApi.look(player.getUniqueId()) < need) {
                    DrawResult r = new DrawResult(DrawStatus.NO_POINTS);
                    r.costAmount = amount;
                    return r;
                }
                pointsApi.take(player.getUniqueId(), need);
            }
        }

        // ---- 7. 保底：该池进度达到阈值时限制到本池保底奖项（只认本池 id）----
        List<RewardDef> eligible = rewards;
        if (cfg.isPityEnabled(pool)) {
            List<LotteryConfig.PityEntry> pity = cfg.getPityPool(pool);
            if (!pity.isEmpty() && st.drawsSinceBigWin >= cfg.getPityAfter(pool)) {
                List<RewardDef> pityPool = new ArrayList<>();
                for (LotteryConfig.PityEntry e : pity) {
                    RewardDef d = findInPool(rewards, e.id);
                    if (d != null) {
                        pityPool.add(d.withWeight(e.weight));
                    }
                }
                if (!pityPool.isEmpty()) {
                    eligible = pityPool;
                }
            }
        }

        // ---- 8. 抽取 ----
        RewardDef def = cfg.rollReward(eligible);
        if (def == null) {
            return new DrawResult(DrawStatus.NO_POOL);
        }

        // ---- 9. 记账（该池）----
        long now = System.currentTimeMillis();
        // 记录产出池，领取时据此播放该池的领取特效
        PendingReward reward = def.createPending(pool);
        // 待领取奖励过期时间（TTL）：0 表示不过期
        int expireSec = cfg.getPendingExpireSeconds();
        if (expireSec > 0) {
            reward.setExpireAt(now + expireSec * 1000L);
        }
        lp.addPending(reward);
        // 个人中奖记录（history.keep > 0 时记录并封顶）
        int keep = cfg.getHistoryKeep();
        if (keep > 0) {
            lp.addWin(now, pool, reward.getDisplay(), keep);
        }
        lp.addDraw();
        st.lastDrawTime = now;
        if (cfg.isDailyLimitEnabled(pool)) {
            rolloverDaily(st);
            st.dailyCount += 1;
        }
        if (cfg.isWeeklyLimitEnabled(pool)) {
            rolloverWeekly(st);
            st.weeklyCount += 1;
        }
        // 保底计数：抽中本池保底奖项则清零，否则累加
        if (cfg.isPityEnabled(pool) && cfg.isPityReward(pool, def.getId())) {
            st.drawsSinceBigWin = 0;
        } else {
            st.drawsSinceBigWin += 1;
        }

        save(lp);

        // ---- 10. 抽奖成功音效与粒子（该池）----
        playDrawEffects(player, pool);

        // ---- 11. 全服广播（该池独立的开关与权重门槛）----
        if (cfg.isBroadcastBigWin(pool)) {
            int below = cfg.getBroadcastBelowWeight(pool);
            if (below <= 0 || def.getWeight() <= below) {
                broadcastBigWin(player, reward.getDisplay());
                playBigWinEffects(player, reward.getDisplay(), pool);
            }
        }

        DrawResult r = new DrawResult(DrawStatus.OK);
        r.reward = reward;
        return r;
    }

    private void rolloverDaily(LotteryPlayer.PoolState st) {
        String key = LotteryMath.dailyKey();
        if (LotteryMath.isNewDailyCycle(st.dailyKey, key)) {
            st.dailyKey = key;
            st.dailyCount = 0;
        }
    }

    private void rolloverWeekly(LotteryPlayer.PoolState st) {
        String key = LotteryMath.weeklyKey();
        if (LotteryMath.isNewWeeklyCycle(st.weeklyKey, key)) {
            st.weeklyKey = key;
            st.weeklyCount = 0;
        }
    }

    /** 在主奖池中按 id 查找奖项定义。 */
    private RewardDef findInPool(List<RewardDef> pool, String id) {
        if (id == null) {
            return null;
        }
        for (RewardDef def : pool) {
            if (id.equals(def.getId())) {
                return def;
            }
        }
        return null;
    }

    // ================================================================
    //  前置条件校验（供 draw() 调用）
    // ================================================================

    /**
     * 校验玩家是否满足前置条件；不满足则返回所要求的条件对象，满足返回 null。
     */
    private LotteryConfig.Requirement checkRequirement(Player player, LotteryConfig.Requirement req) {
        if (req.permission != null && !req.permission.isEmpty()
                && !player.hasPermission(req.permission)) {
            return req;
        }
        if (req.level > 0 && player.getLevel() < req.level) {
            return req;
        }
        if (req.itemMaterial != null && !req.itemMaterial.isEmpty()) {
            if (countMaterial(player, req.itemMaterial) < req.itemAmount) {
                return req;
            }
        }
        return null;
    }

    /** 统计玩家背包中某材质物品的总数量。 */
    private int countMaterial(Player player, String material) {
        Material m = Material.matchMaterial(material);
        if (m == null) {
            return 0;
        }
        int total = 0;
        for (ItemStack it : player.getInventory().getContents()) {
            if (it != null && it.getType() == m) {
                total += it.getAmount();
            }
        }
        return total;
    }

    // ================================================================
    //  占位符辅助（只读，不修改玩家数据）
    // ================================================================

    /** 考虑跨日回滚后的当日已抽次数（跨日则视为 0）。 */
    public int getDailyCountNow(LotteryPlayer lp, String pool) {
        if (lp == null || pool == null) {
            return 0;
        }
        LotteryPlayer.PoolState st = lp.state(pool);
        return LotteryMath.dailyKey().equals(st.dailyKey) ? st.dailyCount : 0;
    }

    /** 考虑跨日回滚后的当日已抽次数（自动使用玩家当前生效池）。 */
    public int getDailyCountNow(LotteryPlayer lp) {
        return getDailyCountNow(lp, resolveEffectivePool(lp));
    }

    /** 考虑跨周回滚后的本周已抽次数（跨周则视为 0）。 */
    public int getWeeklyCountNow(LotteryPlayer lp, String pool) {
        if (lp == null || pool == null) {
            return 0;
        }
        LotteryPlayer.PoolState st = lp.state(pool);
        return LotteryMath.weeklyKey().equals(st.weeklyKey) ? st.weeklyCount : 0;
    }

    /** 考虑跨周回滚后的本周已抽次数（自动使用玩家当前生效池）。 */
    public int getWeeklyCountNow(LotteryPlayer lp) {
        return getWeeklyCountNow(lp, resolveEffectivePool(lp));
    }

    /**
     * 指定奖池的当日剩余可抽次数；该池未启用每日上限时返回 -1（表示无限）。
     */
    public int getDailyRemaining(LotteryPlayer lp, String pool) {
        LotteryConfig cfg = plugin.getLotteryConfig();
        if (pool == null || !cfg.isDailyLimitEnabled(pool)) {
            return -1;
        }
        return Math.max(0, cfg.getDailyLimit(pool) - getDailyCountNow(lp, pool));
    }

    /** 当日剩余可抽次数（自动使用玩家当前生效池）。 */
    public int getDailyRemaining(LotteryPlayer lp) {
        return getDailyRemaining(lp, resolveEffectivePool(lp));
    }

    /**
     * 指定奖池的本周剩余可抽次数；该池未启用每周上限时返回 -1（表示无限）。
     */
    public int getWeeklyRemaining(LotteryPlayer lp, String pool) {
        LotteryConfig cfg = plugin.getLotteryConfig();
        if (pool == null || !cfg.isWeeklyLimitEnabled(pool)) {
            return -1;
        }
        return Math.max(0, cfg.getWeeklyLimit(pool) - getWeeklyCountNow(lp, pool));
    }

    /** 本周剩余可抽次数（自动使用玩家当前生效池）。 */
    public int getWeeklyRemaining(LotteryPlayer lp) {
        return getWeeklyRemaining(lp, resolveEffectivePool(lp));
    }

    /**
     * 指定奖池距触发保底还差多少次；该池未启用保底时返回 -1。
     */
    public int getPityRemaining(LotteryPlayer lp, String pool) {
        LotteryConfig cfg = plugin.getLotteryConfig();
        if (lp == null || pool == null || !cfg.isPityEnabled(pool)) {
            return -1;
        }
        return Math.max(0, cfg.getPityAfter(pool) - lp.state(pool).drawsSinceBigWin);
    }

    /** 距触发保底还差多少次（自动使用玩家当前生效池）。 */
    public int getPityRemaining(LotteryPlayer lp) {
        return getPityRemaining(lp, resolveEffectivePool(lp));
    }

    /** 指定奖池的冷却剩余毫秒（无冷却或已过冷却则返回 0）。 */
    public long getCooldownRemainingMillis(LotteryPlayer lp, String pool) {
        if (lp == null || pool == null) {
            return 0;
        }
        int cooldown = plugin.getLotteryConfig().getCooldownSeconds(pool);
        if (cooldown <= 0) {
            return 0;
        }
        long elapsed = System.currentTimeMillis() - lp.state(pool).lastDrawTime;
        long need = cooldown * 1000L;
        return Math.max(0, need - elapsed);
    }

    /** 冷却剩余毫秒（自动使用玩家当前生效池）。 */
    public long getCooldownRemainingMillis(LotteryPlayer lp) {
        return getCooldownRemainingMillis(lp, resolveEffectivePool(lp));
    }

    /** 玩家当前生效池的上次抽奖时间戳（毫秒），无可用池时为 0。 */
    public long getLastDrawTimeNow(LotteryPlayer lp) {
        String pool = lp == null ? null : resolveEffectivePool(lp);
        return pool == null ? 0L : lp.state(pool).lastDrawTime;
    }

    /**
     * 玩家今日在所有奖池的合计抽奖次数（跨日则视为 0）。
     * <p>用于全服日榜这类「不分池」的统计口径。</p>
     */
    public int getDailyCountTotal(LotteryPlayer lp) {
        if (lp == null) {
            return 0;
        }
        String key = LotteryMath.dailyKey();
        int sum = 0;
        if (lp.getPoolStates().isEmpty() && key.equals(lp.getDailyKey())) {
            sum += lp.getDailyCount();
        }
        for (LotteryPlayer.PoolState s : lp.getPoolStates().values()) {
            if (key.equals(s.dailyKey)) {
                sum += s.dailyCount;
            }
        }
        return sum;
    }

    /** 玩家本周在所有奖池的合计抽奖次数（跨周则视为 0）。 */
    public int getWeeklyCountTotal(LotteryPlayer lp) {
        if (lp == null) {
            return 0;
        }
        String key = LotteryMath.weeklyKey();
        int sum = 0;
        if (lp.getPoolStates().isEmpty() && key.equals(lp.getWeeklyKey())) {
            sum += lp.getWeeklyCount();
        }
        for (LotteryPlayer.PoolState s : lp.getPoolStates().values()) {
            if (key.equals(s.weeklyKey)) {
                sum += s.weeklyCount;
            }
        }
        return sum;
    }

    /**
     * 清零该玩家所有奖池的冷却、日周计数与保底进度（保留待领取与中奖记录）。
     * 供后台「reset」使用。
     */
    public void resetCounters(LotteryPlayer lp) {
        if (lp == null) {
            return;
        }
        for (LotteryPlayer.PoolState s : lp.getPoolStates().values()) {
            s.lastDrawTime = 0L;
            s.dailyCount = 0;
            s.weeklyCount = 0;
            s.drawsSinceBigWin = 0;
        }
        lp.clearLegacyState();
        lp.setTotalDraws(0);
    }

    private void broadcastBigWin(Player player, String display) {
        String msg = plugin.getMessageManager().get("lottery.broadcast.big-win",
                new HashMap<String, String>() {{
                    put("player", player.getName());
                    put("reward", display);
                }});
        for (Player p : Bukkit.getOnlinePlayers()) {
            Text.send(p, msg);
        }
    }

    // ================================================================
    //  音效与动画效果
    // ================================================================

    /**
     * 播放抽奖成功的特效（该池的 draw 场景）。
     */
    private void playDrawEffects(Player player, String pool) {
        playSceneEffects(player, pool, "draw", null);
    }

    /**
     * 播放领取成功的特效（按产出该奖励的池；无池信息时回落默认池）。
     */
    private void playClaimEffects(Player player, String pool) {
        playSceneEffects(player, pool, "claim", null);
    }

    /**
     * 播放大额中奖的标题与专属音效（该池的 big-win 场景）。
     */
    private void playBigWinEffects(Player player, String rewardDisplay, String pool) {
        playSceneEffects(player, pool, "big-win", rewardDisplay);
    }

    /**
     * 执行某个场景的全部原子特效（v8：支持引用与叠加）。
     *
     * <p>音效与粒子按列表顺序全部生效；标题因 {@code sendTitle} 会互相覆盖，
     * 只取列表中最靠后的一条（配置层已对「同场景多标题」告警）。</p>
     *
     * @param pool         奖池名；领取场景传入产出池，空则回落默认池
     * @param scene        draw / claim / big-win
     * @param rewardDisplay 大奖标题里 {reward} 的替换值；其他场景传 null
     */
    private void playSceneEffects(Player player, String pool, String scene, String rewardDisplay) {
        try {
            List<EffectSpec> specs = plugin.getLotteryConfig().getSceneEffects(pool, scene);
            if (specs.isEmpty()) {
                return;
            }
            EffectSpec title = null;
            for (EffectSpec spec : specs) {
                switch (spec.kind) {
                    case SOUND:
                        playSoundSafe(player, spec.sound, spec.volume, spec.pitch);
                        break;
                    case PARTICLE:
                        spawnParticlesSafe(player, spec.particle, spec.count,
                                spec.offsetX, spec.offsetY, spec.offsetZ, spec.extra);
                        break;
                    case TITLE:
                        title = spec;
                        break;
                    default:
                        break;
                }
            }
            if (title != null) {
                String subtitle = title.subtitle == null ? "" : title.subtitle;
                if (rewardDisplay != null) {
                    subtitle = subtitle.replace("{reward}", rewardDisplay);
                }
                try {
                    player.sendTitle(Text.color(title.title), Text.color(subtitle),
                            title.fadeIn, title.stay, title.fadeOut);
                } catch (Throwable ignored) {
                    // 低版本服务端不支持 sendTitle 时忽略
                }
            }
        } catch (Throwable t) {
            // 特效只是附加反馈：配置写错绝不允许影响抽奖/领取主流程
            plugin.getLogger().warning("[特效] 播放 " + scene + " 场景失败（已忽略）: " + t);
        }
    }

    /**
     * 安全播放音效：音效名无效或播放失败时静默忽略，不影响主流程。
     */
    private void playSoundSafe(Player player, String soundName, float volume, float pitch) {
        if (soundName == null || soundName.isEmpty()) {
            return;
        }
        try {
            org.bukkit.Sound sound = org.bukkit.Sound.valueOf(soundName);
            player.playSound(player.getLocation(), sound, volume, pitch);
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("[效果] 音效名称无效: " + soundName);
        } catch (Throwable ignored) {
            // 播放失败静默忽略
        }
    }

    /**
     * 安全生成粒子效果：粒子名无效或生成失败时静默忽略。
     */
    private void spawnParticlesSafe(Player player, String particleName, int count,
                                     double offsetX, double offsetY, double offsetZ, double extra) {
        if (particleName == null || particleName.isEmpty()) {
            return;
        }
        try {
            org.bukkit.Particle particle = org.bukkit.Particle.valueOf(particleName);
            player.spawnParticle(particle, player.getLocation().add(0, 1, 0),
                    count, offsetX, offsetY, offsetZ, extra);
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("[效果] 粒子名称无效: " + particleName);
        } catch (Throwable ignored) {
            // 生成失败静默忽略
        }
    }

    // ================================================================
    //  领取
    // ================================================================

    public static class ClaimResult {
        public int claimed;
        public int failed;
        /** 本次操作清理掉的已过期奖励数量 */
        public int expired;
        /** 部分成功的奖励数（物品因背包空间不足仅部分放入，剩余数量已写回并保留在待领取列表） */
        public int partial;
        public final List<String> failures = new ArrayList<>();
    }

    /**
     * 移除玩家已过期（TTL 失效）的待领取奖励。
     *
     * @return 实际清理掉的条数
     */
    public int pruneExpired(LotteryPlayer lp, long nowMillis) {
        if (lp.getPending().isEmpty()) {
            return 0;
        }
        int before = lp.getPending().size();
        lp.getPending().removeIf(reward -> reward.isExpired(nowMillis));
        return before - lp.getPending().size();
    }

    /**
     * 将毫秒时长格式化为中文短描述，用于展示奖励剩余有效时间。
     * 时间单位词由语言文件 {@code web.time.*} 提供，缺失时回退内置中文。
     */
    public static String formatRemaining(long ms) {
        if (ms <= 0) {
            return Messages.t("web.time.zero", "0秒");
        }
        long s = ms / 1000;
        long d = s / 86400;
        s %= 86400;
        long h = s / 3600;
        s %= 3600;
        long m = s / 60;
        s %= 60;
        StringBuilder sb = new StringBuilder();
        if (d > 0) {
            sb.append(d).append(Messages.t("web.time.day", "天"));
        }
        if (h > 0) {
            sb.append(h).append(Messages.t("web.time.hour", "时"));
        }
        if (m > 0) {
            sb.append(m).append(Messages.t("web.time.minute", "分"));
        }
        if (s > 0 || sb.length() == 0) {
            sb.append(s).append(Messages.t("web.time.second", "秒"));
        }
        return sb.toString();
    }

    /**
     * 领取待领取奖励。
     *
     * @param target null / "all" 表示领取全部；否则按序号（从 1 开始）或 claimId 前缀匹配
     */
    public ClaimResult claim(Player player, String target) {
        LotteryPlayer lp = getOrLoad(player);
        ClaimResult result = new ClaimResult();
        // 先清理已过期奖励
        long now = System.currentTimeMillis();
        result.expired = pruneExpired(lp, now);
        if (result.expired > 0) {
            save(lp);
        }
        if (!lp.hasPending()) {
            return result;
        }

        List<PendingReward> toClaim = new ArrayList<>();
        if (target == null || target.equalsIgnoreCase("all")) {
            toClaim.addAll(new ArrayList<>(lp.getPending()));
        } else {
            PendingReward chosen = findByTarget(lp, target);
            if (chosen != null) {
                toClaim.add(chosen);
            }
        }

        for (PendingReward reward : toClaim) {
            int originalAmount = reward.getItemAmount();
            if (grant(player, reward)) {
                lp.removePending(reward.getClaimId());
                result.claimed++;
            } else {
                // 区分完全失败与部分成功：仅 ITEM 类型可能部分发放
                if (reward.getType() == PendingReward.Type.ITEM
                        && reward.getItemAmount() > 0
                        && reward.getItemAmount() < originalAmount) {
                    // 部分成功：grant() 已将剩余数量写回 reward，奖励保留在待领取列表
                    result.partial++;
                } else {
                    result.failed++;
                    result.failures.add(reward.getDisplay());
                }
            }
        }
        if (result.claimed > 0 || result.partial > 0) {
            save(lp);
        }
        // 领取成功音效（按产出该奖励的池；一次领取多池奖励时取首个非空池）
        if (result.claimed > 0) {
            String claimPool = null;
            for (PendingReward reward : toClaim) {
                String p = reward.getPool();
                if (p != null && !p.isEmpty()) {
                    claimPool = p;
                    break;
                }
            }
            playClaimEffects(player, claimPool);
        }
        return result;
    }

    private PendingReward findByTarget(LotteryPlayer lp, String target) {
        Integer idx = parseInt(target);
        if (idx != null && idx >= 1 && idx <= lp.getPending().size()) {
            return lp.getPending().get(idx - 1);
        }
        for (PendingReward reward : lp.getPending()) {
            if (reward.getClaimId().toString().startsWith(target)) {
                return reward;
            }
        }
        return null;
    }

    private boolean grant(Player player, PendingReward reward) {
        switch (reward.getType()) {
            case MONEY:
                if (economy == null) {
                    return false;
                }
                economy.depositPlayer(player, reward.getValue());
                return true;
            case POINTS:
                if (pointsApi == null) {
                    return false;
                }
                pointsApi.give(player.getUniqueId(), (int) Math.floor(reward.getValue()));
                return true;
            case ITEM:
                ItemStack item = buildItem(reward);
                if (item == null) {
                    return false;
                }
                int originalAmount = item.getAmount();
                Map<Integer, ItemStack> left = player.getInventory().addItem(item);
                if (left.isEmpty()) {
                    return true;
                }
                // 背包空间不足：统计未能放入的剩余数量
                int remaining = 0;
                for (ItemStack leftover : left.values()) {
                    if (leftover != null) {
                        remaining += leftover.getAmount();
                    }
                }
                if (remaining >= originalAmount) {
                    // 完全未放入，视为发放失败
                    return false;
                }
                // 部分成功：将剩余数量写回奖励，保留在待领取列表供下次领取
                // （避免玩家重复领取已放入背包的部分）
                reward.setItemAmount(remaining);
                return false;
            case COMMAND:
                String cmd = reward.getCommand()
                        .replace("{player}", player.getName())
                        .replace("{uuid}", player.getUniqueId().toString());
                return plugin.getServer().dispatchCommand(plugin.getServer().getConsoleSender(), cmd);
            default:
                return false;
        }
    }

    private ItemStack buildItem(PendingReward reward) {
        Material material = Material.matchMaterial(reward.getMaterial() == null ? "" : reward.getMaterial());
        if (material == null) {
            plugin.getLogger().warning("奖励物品材质无效: " + reward.getMaterial());
            return null;
        }
        ItemStack item = new ItemStack(material, Math.max(1, reward.getItemAmount()), (short) reward.getDurability());
        if (item.hasItemMeta()) {
            applyMeta(item, reward);
        }
        // 原始 NBT（尽力而为，1.12.2 仅当服务端提供 NMS 时生效）
        if (reward.getNbt() != null && !reward.getNbt().isEmpty()) {
            item = NbtHelper.applyNbt(item, reward.getNbt());
        }
        return item;
    }

    private void applyMeta(ItemStack item, PendingReward reward) {
        org.bukkit.inventory.meta.ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return;
        }
        if (reward.getItemName() != null) {
            meta.setDisplayName(Text.color(reward.getItemName()));
        }
        if (reward.getLore() != null && !reward.getLore().isEmpty()) {
            meta.setLore(Text.color(reward.getLore()));
        }
        if (reward.getEnchants() != null) {
            for (Map.Entry<String, Integer> entry : reward.getEnchants().entrySet()) {
                org.bukkit.enchantments.Enchantment enchantment =
                        org.bukkit.enchantments.Enchantment.getByName(entry.getKey());
                if (enchantment != null) {
                    meta.addEnchant(enchantment, entry.getValue(), true);
                }
            }
        }
        NbtHelper.applyCustomModelData(meta, reward.getCustomModelData());
        item.setItemMeta(meta);
    }

    private Integer parseInt(String input) {
        try {
            return Integer.parseInt(input);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ================================================================
    //  网页后台专用操作：直接发放 / 重置 / 切换奖池
    // ================================================================

    /**
     * 绕过抽奖与待领取，直接把一个奖项定义发放给在线玩家（后台「直接发放」）。
     *
     * @return null 表示成功；否则为失败原因（如背包空间不足、经济插件缺失）
     */
    public String giveDirect(Player player, RewardDef def) {
        if (def == null) {
            return Messages.t("web.give.reward-invalid", "奖项不存在或配置无效");
        }
        PendingReward reward = def.createPending();
        int original = reward.getItemAmount();
        if (grant(player, reward)) {
            return null;
        }
        // 物品部分放入：grant 已把剩余数量写回 reward，明确提示剩余数量
        if (reward.getType() == PendingReward.Type.ITEM && reward.getItemAmount() > 0
                && reward.getItemAmount() < original) {
            return Messages.t("web.give.bag-full", "背包空间不足，尚有 {amount} 个未发放: {reward}",
                    Placeholders.of("amount", String.valueOf(reward.getItemAmount()))
                            .and("reward", String.valueOf(def.getDisplay())).build());
        }
        return Messages.t("web.give.failed", "发放失败: {reward}",
                Placeholders.of("reward", String.valueOf(def.getDisplay())).build());
    }

    /**
     * 重置目标玩家的指定数据（后台「重置领取」）。
     * <p>v7 起冷却 / 日周计数 / 保底都按奖池分账，因此 pity / limits / cooldown
     * 三项会作用于该玩家名下全部奖池的状态。</p>
     *
     * @param scopes 待重置项：pending / pity / limits / pool / cooldown / all
     * @return 实际被重置的项中文描述（用于回执）
     */
    public List<String> resetPlayer(Player target, List<String> scopes) {
        LotteryPlayer lp = getOrLoad(target);
        boolean all = scopes.contains("all");
        List<String> done = new ArrayList<>();
        if (all || scopes.contains("pending")) {
            lp.getPending().clear();
            done.add(Messages.t("web.reset.pending", "待领取奖励"));
        }
        if (all || scopes.contains("pity")) {
            forEachPoolState(lp, s -> s.drawsSinceBigWin = 0);
            done.add(Messages.t("web.reset.pity", "保底计数"));
        }
        if (all || scopes.contains("limits")) {
            forEachPoolState(lp, s -> {
                s.dailyCount = 0;
                s.weeklyCount = 0;
            });
            done.add(Messages.t("web.reset.limits", "每日/每周计数"));
        }
        if (all || scopes.contains("pool")) {
            lp.setActivePool("");
            done.add(Messages.t("web.reset.pool", "当前奖池"));
        }
        if (all || scopes.contains("cooldown")) {
            forEachPoolState(lp, s -> s.lastDrawTime = 0L);
            done.add(Messages.t("web.reset.cooldown", "抽奖冷却"));
        }
        save(lp);
        return done;
    }

    /**
     * 对玩家的全部奖池状态执行同一操作。
     * <p>若玩家还没有任何池状态、但持有旧档全局计数，则先按当前生效池
     * 落一份状态，保证重置不会漏掉旧数据。</p>
     */
    private void forEachPoolState(LotteryPlayer lp, java.util.function.Consumer<LotteryPlayer.PoolState> action) {
        if (lp.getPoolStates().isEmpty() && lp.hasLegacyState()) {
            String pool = resolveEffectivePool(lp);
            lp.state(pool == null ? "default" : pool);
        }
        for (LotteryPlayer.PoolState s : lp.getPoolStates().values()) {
            action.accept(s);
        }
    }

    /**
     * 切换玩家当前生效奖池。
     *
     * @param poolName 奖池名；空串表示恢复默认
     * @param force    后台操作传 true（可切到未生效/禁用奖池）；玩家自助传 false
     * @return null 表示成功；否则为失败原因
     */
    public String switchPool(Player player, String poolName, boolean force) {
        soys.soysoceanbox.config.LotteryConfig cfg = plugin.getLotteryConfig();
        LotteryPlayer lp = getOrLoad(player);
        if (poolName == null || poolName.isEmpty()) {
            lp.setActivePool("");
            save(lp);
            return null;
        }
        if (!cfg.getPoolNames().contains(poolName)) {
            return Messages.t("web.pool.not-found", "奖池不存在: {pool}",
                    Placeholders.of("pool", poolName).build());
        }
        if (!force) {
            if (!cfg.isPoolEnabled(poolName)) {
                return Messages.t("web.pool.disabled-switch", "奖池已被禁用: {pool}",
                        Placeholders.of("pool", poolName).build());
            }
            if (!cfg.isPoolActive(poolName, System.currentTimeMillis())) {
                return Messages.t("web.pool.out-of-window", "奖池当前不在生效窗口内: {pool}",
                        Placeholders.of("pool", poolName).build());
            }
        }
        lp.setActivePool(poolName);
        save(lp);
        return null;
    }
}
