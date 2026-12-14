package soys.soysoceanbox.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import soys.soysoceanbox.SOYSOceanBox;
import soys.soysoceanbox.lottery.LotteryMath;
import soys.soysoceanbox.lottery.RewardDef;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 抽奖规则（lottery.yml）+ 多奖池（pools.yml）+ 特效库（effects.yml）三文件访问器。
 *
 * <p>三文件独立读写、独立 reload，避免不同页面/场景互相覆盖对方的写入：</p>
 * <ul>
 *   <li>{@code rules} = lottery.yml：TTL / 历史条数 / 默认奖池 / 玩家切换开关；</li>
 *   <li>{@code pools} = pools.yml：pools 块（含每池行为规则与可选 effects）；</li>
 *   <li>{@code effects} = effects.yml：presets 具名特效库 + defaults 全局默认挂载。</li>
 * </ul>
 */
public class LotteryConfig {

    private static final String RULES_FILE = "lottery.yml";
    private static final String POOLS_FILE = "pools.yml";
    private static final String EFFECTS_FILE = "effects.yml";

    private final SOYSOceanBox plugin;

    /** lottery.yml：全局项 + 默认奖池名 + 玩家切换开关（不含 pools 块）。 */
    private FileConfiguration rules;

    /** pools.yml：仅 pools 块。 */
    private FileConfiguration pools;

    /** effects.yml：presets 特效库 + defaults 全局默认。 */
    private FileConfiguration effects;

    /**
     * 特效解析缓存：{@code "池名|场景" -> 已编译的原子特效列表}。
     *
     * <p>抽奖属于高频路径，不能每次播放都解析 YAML；缓存随 reload 整体重建。</p>
     */
    private final Map<String, List<EffectSpec>> effectCache = new LinkedHashMap<>();

    /** 各文件当前期望的 config-version，升级时合并到此版本。 */
    private static final int EXPECTED_VERSION = 9;

    public LotteryConfig(SOYSOceanBox plugin) {
        this.plugin = plugin;
        reload();
    }

    /**
     * 重载全部配置文件。顺序固定为「先奖池、再特效、最后规则」：
     * loadPools 可能把旧 lottery.yml 内的 pools 段搬走，loadEffects 可能把
     * lottery.yml 残留的 effects 段搬走，之后 loadRules 才能读到干净的文件。
     */
    public void reload() {
        this.pools = loadPools();
        this.effects = loadEffects();
        this.rules = loadRules();
        effectCache.clear();
    }

    /** 仅重载奖池文件，供「礼包列表」页保存后调用，避免连带重写规则文件。 */
    public void reloadPools() {
        this.pools = loadPools();
        // 奖池块里可以内联 effects，池文件一旦变化必须让特效缓存失效
        effectCache.clear();
    }

    /** 仅重载特效库（effects.yml），供手工编辑后热重载。 */
    public void reloadEffects() {
        this.effects = loadEffects();
        effectCache.clear();
    }

    /** 加载 pools.yml；首次启动时自动从旧 lottery.yml 迁移存量奖池。 */
    private FileConfiguration loadPools() {
        File file = new File(plugin.getDataFolder(), POOLS_FILE);
        if (!file.isFile()) {
            migrateLegacyPools(file);
            if (!file.isFile()) {
                plugin.saveResource(POOLS_FILE, false);
            }
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        // v5 裸列表 → v6 配置块（对新文件是空操作，对迁移来的旧数据兜底）
        if (ConfigUpgrader.migratePoolsV6(cfg)) {
            try {
                cfg.save(file);
            } catch (Exception e) {
                plugin.getLogger().warning("[" + POOLS_FILE + "] 结构升级保存失败: " + e.getMessage());
            }
        }
        // v6 → v7：把 lottery.yml 的全局规则下沉到每个奖池（幂等，可重复执行）
        migrateRulesToPools(file);
        return YamlConfiguration.loadConfiguration(file);
    }

    /**
     * v6 → v7 规则下沉：若 lottery.yml 仍带全局行为规则（冷却 / 消耗 / 条件 /
     * 限额 / 保底 / 广播），逐池复制进 pools.yml 后从 lottery.yml 删除，
     * 保证升级后每个奖池自洽、互不影响。
     */
    private void migrateRulesToPools(File poolsFile) {
        File rulesFile = new File(plugin.getDataFolder(), RULES_FILE);
        if (!rulesFile.isFile() || !poolsFile.isFile()) {
            return;
        }
        YamlConfiguration rulesCfg = YamlConfiguration.loadConfiguration(rulesFile);
        YamlConfiguration poolsCfg = YamlConfiguration.loadConfiguration(poolsFile);
        if (!ConfigUpgrader.migrateRulesV7(rulesCfg, poolsCfg)) {
            return;
        }
        try {
            poolsCfg.save(poolsFile);
            rulesCfg.save(rulesFile);
            plugin.getLogger().info("[规则下沉] 已将全局抽奖规则复制进每个奖池（" + POOLS_FILE
                    + "），并从 " + RULES_FILE + " 移除");
        } catch (Exception e) {
            plugin.getLogger().warning("[规则下沉] 保存失败: " + e.getMessage());
        }
    }

    /**
     * 一次性迁移：v6 之前 pools 段位于 lottery.yml。检出后写入 pools.yml，
     * 并从 lottery.yml 移除，保证用户自定义奖池不丢失。
     */
    private void migrateLegacyPools(File target) {
        File rulesFile = new File(plugin.getDataFolder(), RULES_FILE);
        if (!rulesFile.isFile()) {
            return;
        }
        FileConfiguration old = YamlConfiguration.loadConfiguration(rulesFile);
        Object legacy = old.get("pools");
        if (legacy == null) {
            return;
        }
        try {
            YamlConfiguration migrated = new YamlConfiguration();
            migrated.set("pools", legacy);
            migrated.save(target);
            old.set("pools", null);
            old.save(rulesFile);
            plugin.getLogger().info("[" + POOLS_FILE + "] 已从 lottery.yml 迁移存量奖池配置");
        } catch (Exception e) {
            plugin.getLogger().warning("[" + POOLS_FILE + "] 存量奖池迁移失败: " + e.getMessage());
        }
    }

    /**
     * v7 → v8 特效独立：把 lottery.yml 残留的 {@code effects} 段转换成本文件的
     * presets + defaults 后从 lottery.yml 删除。
     *
     * <p>迁移只补本文件缺失的键，用户已有的 presets / defaults 一律保留，
     * 因此重复执行是幂等的。</p>
     */
    private void migrateEffectsFromRules(File effectsFile) {
        File rulesFile = new File(plugin.getDataFolder(), RULES_FILE);
        if (!rulesFile.isFile()) {
            return;
        }
        FileConfiguration rulesCfg = YamlConfiguration.loadConfiguration(rulesFile);
        if (!rulesCfg.isConfigurationSection("effects")) {
            return;
        }
        YamlConfiguration effectsCfg = effectsFile.isFile()
                ? YamlConfiguration.loadConfiguration(effectsFile)
                : new YamlConfiguration();
        if (!ConfigUpgrader.migrateEffectsV8(rulesCfg, effectsCfg)) {
            return;
        }
        try {
            effectsCfg.save(effectsFile);
            rulesCfg.save(rulesFile);
            plugin.getLogger().info("[特效独立] 已把 " + RULES_FILE + " 的 effects 段迁移到 "
                    + EFFECTS_FILE + "（presets + defaults）");
        } catch (Exception e) {
            plugin.getLogger().warning("[特效独立] 迁移保存失败: " + e.getMessage());
        }
    }

    /** 加载 effects.yml：缺文件先尝试从旧配置迁移，再释放内置模板；版本落后则补缺失键。 */
    private FileConfiguration loadEffects() {
        File file = new File(plugin.getDataFolder(), EFFECTS_FILE);
        if (!file.isFile()) {
            // 旧版把 effects 放在 lottery.yml：先迁移出用户真实配置，避免被模板默认值覆盖
            migrateEffectsFromRules(file);
        }
        if (!file.isFile()) {
            plugin.saveResource(EFFECTS_FILE, false);
        } else {
            // 文件已存在但 lottery.yml 仍残留 effects（升级中途失败等）→ 再合并一次
            migrateEffectsFromRules(file);
        }
        FileConfiguration user = YamlConfiguration.loadConfiguration(file);
        FileConfiguration defaults = loadDefaults(EFFECTS_FILE);
        if (defaults != null && ConfigUpgrader.mergeDefaults(user, defaults, EXPECTED_VERSION)) {
            try {
                user.save(file);
                plugin.getLogger().info("[" + EFFECTS_FILE + "] 已自动升级到 config-version "
                        + EXPECTED_VERSION);
            } catch (Exception e) {
                plugin.getLogger().warning("[" + EFFECTS_FILE + "] 升级保存失败: " + e.getMessage());
            }
        }
        return YamlConfiguration.loadConfiguration(file);
    }

    /** 加载 lottery.yml：缺文件则释放默认配置；版本落后则合并缺失键。 */
    private FileConfiguration loadRules() {
        File file = new File(plugin.getDataFolder(), RULES_FILE);
        if (!file.isFile()) {
            plugin.saveResource(RULES_FILE, false);
            return YamlConfiguration.loadConfiguration(file);
        }
        FileConfiguration user = YamlConfiguration.loadConfiguration(file);
        FileConfiguration defaults = loadDefaults(RULES_FILE);
        boolean merged = defaults != null
                && ConfigUpgrader.mergeDefaults(user, defaults, EXPECTED_VERSION);
        if (merged) {
            try {
                user.save(file);
                plugin.getLogger().info("[" + RULES_FILE + "] 已自动升级到 config-version "
                        + EXPECTED_VERSION);
            } catch (Exception e) {
                plugin.getLogger().warning("[" + RULES_FILE + "] 升级保存失败: " + e.getMessage());
            }
        }
        return YamlConfiguration.loadConfiguration(file);
    }

    /** 读取 jar 内置的默认配置作为升级基准。 */
    private FileConfiguration loadDefaults(String name) {
        try (InputStream in = plugin.getResource(name)) {
            if (in == null) {
                return null;
            }
            return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException e) {
            return null;
        }
    }

    /** lottery.yml（规则）原始配置，「抽奖规则」页读写此对象。 */
    public FileConfiguration raw() {
        return rules;
    }

    /** pools.yml（奖池）原始配置，「礼包列表」页读写此对象。 */
    public FileConfiguration rawPools() {
        return pools;
    }

    // ================================================================
    //  单池行为规则（v7：每个奖池完全自洽）
    // ================================================================

    /** 取奖池配置块；名称无效时回退默认池。 */
    private ConfigurationSection poolBlock(String name) {
        return pools.getConfigurationSection("pools." + resolvePoolName(name));
    }

    /** 该奖池两次抽奖之间的最小间隔（秒），0 = 无冷却 */
    public int getCooldownSeconds(String pool) {
        ConfigurationSection b = poolBlock(pool);
        return b == null ? 3 : Math.max(0, b.getInt("cooldown-seconds", 3));
    }

    /** 该奖池是否消耗货币/点券 */
    public boolean isCostEnabled(String pool) {
        ConfigurationSection b = poolBlock(pool);
        return b != null && b.getBoolean("cost.enabled", false);
    }

    /** 该奖池的消耗类型：money（Vault 经济）或 points（PlayerPoints） */
    public String getCostType(String pool) {
        ConfigurationSection b = poolBlock(pool);
        return b == null ? "points" : b.getString("cost.type", "points").toLowerCase();
    }

    /** 该奖池每次抽奖消耗的数量 */
    public double getCostAmount(String pool) {
        ConfigurationSection b = poolBlock(pool);
        return b == null ? 0 : b.getDouble("cost.amount", 0);
    }

    /** 该奖池中奖后是否全服广播 */
    public boolean isBroadcastBigWin(String pool) {
        ConfigurationSection b = poolBlock(pool);
        return b != null && b.getBoolean("broadcast.enabled", false);
    }

    /** 该奖池触发全服广播的最高权重，0 = 不按权重筛选（即所有中奖都广播） */
    public int getBroadcastBelowWeight(String pool) {
        ConfigurationSection b = poolBlock(pool);
        return b == null ? 0 : b.getInt("broadcast.below-weight", 0);
    }

    // ================================================================
    //  待领取奖励过期（TTL）
    // ================================================================

    /**
     * 待领取奖励的过期时间（秒），0 = 永不过期。
     * 抽奖瞬间按「当前时间 + 该秒数」固化到每条奖励上；过期的奖励在
     * claim / list 时自动清理并落盘。
     */
    public int getPendingExpireSeconds() {
        return Math.max(0, rules.getInt("pending.expire-after", 0));
    }

    // ================================================================
    //  个人中奖记录
    // ================================================================

    /**
     * 个人中奖记录保留条数（仅保留最近 N 条），0 = 不记录以节省空间。
     */
    public int getHistoryKeep() {
        return Math.max(0, rules.getInt("history.keep", 50));
    }

    // ================================================================
    //  单次抽奖上限
    // ================================================================

    /**
     * 一次请求最多允许连抽的次数（指令 / 网页 / 后台代抽共用）。
     *
     * <p>配置键 {@code draw.max-times}，默认 10；配置非法（&lt; 1）时按 1 处理，
     * 避免出现「上限为 0 导致完全抽不了」的死配置。</p>
     */
    public int getMaxDrawTimes() {
        return Math.max(1, rules.getInt("draw.max-times", 10));
    }

    // ================================================================
    //  多奖池
    // ================================================================

    /** 默认奖池名称 */
    public String getDefaultPoolName() {
        return rules.getString("default-pool", "default");
    }

    /** 是否允许玩家自行切换奖池 */
    public boolean isPlayerSwitchAllowed() {
        return rules.getBoolean("allow-player-switch", true);
    }

    /** 所有已配置的奖池名称 */
    public List<String> getPoolNames() {
        ConfigurationSection section = pools.getConfigurationSection("pools");
        if (section == null) {
            return Collections.singletonList(getDefaultPoolName());
        }
        return new ArrayList<>(section.getKeys(false));
    }

    /**
     * 按名称读取奖池奖项列表；名称无效时回退到默认奖池。
     * <p>v6 结构：奖项位于 {@code pools.<名称>.rewards} 列表。</p>
     */
    public List<RewardDef> getRewardPool(String name) {
        String resolved = resolvePoolName(name);
        ConfigurationSection block = pools.getConfigurationSection("pools." + resolved);
        List<RewardDef> pool = new ArrayList<>();
        if (block == null) {
            return pool;
        }
        int autoIndex = 0;
        for (Map<?, ?> raw : block.getMapList("rewards")) {
            // getMapList 元素为 Map<?,?>，转为 String 键 Map
            Map<String, Object> map = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : raw.entrySet()) {
                map.put(String.valueOf(e.getKey()), e.getValue());
            }
            // 奖项未显式 id 时用索引兜底，保证 id 非空
            Object idVal = map.get("id");
            if (idVal == null || idVal.toString().isEmpty()) {
                map.put("id", "reward_" + autoIndex);
            }
            RewardDef def = RewardDef.fromMap(map);
            if (def != null) {
                pool.add(def);
            }
            autoIndex++;
        }
        return pool;
    }

    /**
     * 奖池是否被管理员启用（enabled 开关）。配置块缺失时视为启用。
     */
    public boolean isPoolEnabled(String name) {
        ConfigurationSection block = pools.getConfigurationSection(
                "pools." + resolvePoolName(name));
        return block == null || block.getBoolean("enabled", true);
    }

    /** 解析奖池名：空则默认；配置块不存在则回退默认。 */
    private String resolvePoolName(String name) {
        if (name == null || name.isEmpty()) {
            return getDefaultPoolName();
        }
        if (pools.getConfigurationSection("pools." + name) == null
                && !getDefaultPoolName().equals(name)) {
            return getDefaultPoolName();
        }
        return name;
    }

    /** 读取默认奖池（向后兼容） */
    public List<RewardDef> getRewardPool() {
        return getRewardPool(getDefaultPoolName());
    }

    // ================================================================
    //  每日 / 每周上限（按池独立）
    // ================================================================

    public boolean isDailyLimitEnabled(String pool) {
        ConfigurationSection b = poolBlock(pool);
        return b != null && b.getBoolean("limits.daily.enabled", false);
    }

    public int getDailyLimit(String pool) {
        ConfigurationSection b = poolBlock(pool);
        return b == null ? 0 : Math.max(0, b.getInt("limits.daily.amount", 0));
    }

    public boolean isWeeklyLimitEnabled(String pool) {
        ConfigurationSection b = poolBlock(pool);
        return b != null && b.getBoolean("limits.weekly.enabled", false);
    }

    public int getWeeklyLimit(String pool) {
        ConfigurationSection b = poolBlock(pool);
        return b == null ? 0 : Math.max(0, b.getInt("limits.weekly.amount", 0));
    }

    // ================================================================
    //  概率保底（按池独立）
    // ================================================================

    /** 该奖池是否启用保底 */
    public boolean isPityEnabled(String pool) {
        ConfigurationSection b = poolBlock(pool);
        return b != null && b.getBoolean("pity.enabled", false);
    }

    /** 该奖池连续未抽中保底奖项达到该次数后，下一次强制从该池保底奖项抽取 */
    public int getPityAfter(String pool) {
        ConfigurationSection b = poolBlock(pool);
        return b == null ? 50 : Math.max(1, b.getInt("pity.after", 50));
    }

    /**
     * 该奖池的保底奖项列表（带独立权重）。id 必须引用本池 rewards 内的奖项。
     * <p>兼容两种写法：</p>
     * <pre>
     *   pool: [emerald_cmd, diamond]          # 平铺列表，权重均为 1
     *   pool:                                 # 带权重
     *     - id: emerald_cmd
     *       weight: 3
     *     - id: diamond
     *       weight: 1
     * </pre>
     */
    public List<PityEntry> getPityPool(String pool) {
        List<PityEntry> result = new ArrayList<>();
        ConfigurationSection b = poolBlock(pool);
        if (b == null) {
            return result;
        }
        List<?> raw = b.getList("pity.pool");
        if (raw == null) {
            return result;
        }
        for (Object o : raw) {
            if (o instanceof String) {
                result.add(new PityEntry((String) o, 1));
            } else if (o instanceof ConfigurationSection) {
                ConfigurationSection s = (ConfigurationSection) o;
                String id = s.getString("id");
                if (id != null && !id.isEmpty()) {
                    result.add(new PityEntry(id, s.getInt("weight", 1)));
                }
            } else if (o instanceof Map) {
                Map<?, ?> m = (Map<?, ?>) o;
                Object idObj = m.get("id");
                if (idObj != null && !String.valueOf(idObj).isEmpty()) {
                    int w = 1;
                    Object wObj = m.get("weight");
                    if (wObj instanceof Number) {
                        w = ((Number) wObj).intValue();
                    }
                    result.add(new PityEntry(String.valueOf(idObj), w));
                }
            }
        }
        return result;
    }

    /** 判断某奖项 id 是否属于该池的保底池（用于保底计数重置判定）。 */
    public boolean isPityReward(String pool, String id) {
        if (id == null) {
            return false;
        }
        for (PityEntry e : getPityPool(pool)) {
            if (e.id.equals(id)) {
                return true;
            }
        }
        return false;
    }

    /** 保底池条目：奖项 id + 独立权重。 */
    public static class PityEntry {
        public final String id;
        public final int weight;

        public PityEntry(String id, int weight) {
            this.id = id;
            this.weight = Math.max(1, weight);
        }
    }

    // ================================================================
    //  抽奖前置条件（require）
    // ================================================================

    /**
     * 解析该奖池的抽奖前置条件。
     * <p>当 permission / level / item 全部为空或 0 时视为「无限制」，返回 null。</p>
     */
    public Requirement getDrawRequirement(String pool) {
        ConfigurationSection sec = poolBlock(pool);
        if (sec == null) {
            return null;
        }
        String perm = sec.getString("require.permission", "");
        int level = sec.getInt("require.level", 0);
        String mat = sec.getString("require.item.material", "");
        int amt = Math.max(1, sec.getInt("require.item.amount", 1));
        boolean hasPerm = perm != null && !perm.isEmpty();
        boolean hasLevel = level > 0;
        boolean hasItem = mat != null && !mat.isEmpty();
        if (!hasPerm && !hasLevel && !hasItem) {
            return null;
        }
        return new Requirement(hasPerm ? perm : "", level, hasItem ? mat : "", amt);
    }

    /**
     * 抽奖前置条件：需持有某权限、需达到指定经验等级、需在背包中持有指定物品。
     * 任意一项不满足即禁止抽奖。
     */
    public static class Requirement {
        public final String permission;
        public final int level;
        public final String itemMaterial;
        public final int itemAmount;

        public Requirement(String permission, int level, String itemMaterial, int itemAmount) {
            this.permission = permission == null ? "" : permission;
            this.level = level;
            this.itemMaterial = itemMaterial == null ? "" : itemMaterial;
            this.itemAmount = itemAmount;
        }

        /** 将条件拼接为可读文本，用于向玩家提示缺失项。 */
        public String describe() {
            java.util.List<String> parts = new java.util.ArrayList<>();
            if (permission != null && !permission.isEmpty()) {
                parts.add("权限 " + permission);
            }
            if (level > 0) {
                parts.add("等级 " + level);
            }
            if (itemMaterial != null && !itemMaterial.isEmpty()) {
                parts.add(itemMaterial + " x" + itemAmount);
            }
            return String.join(" / ", parts);
        }
    }

    // ================================================================
    //  限时 / 节日奖池
    // ================================================================

    /**
     * 判断指定奖池在给定时刻是否处于生效窗口内。
     * 未配置 start/end 的奖池视为常驻（始终生效）。
     */
    public boolean isPoolActive(String name, long nowMillis) {
        ConfigurationSection sec = pools.getConfigurationSection(
                "pools." + resolvePoolName(name));
        if (sec == null) {
            return false;
        }
        // 管理员禁用的奖池不生效
        if (!sec.getBoolean("enabled", true)) {
            return false;
        }
        String start = sec.getString("start", "");
        String end = sec.getString("end", "");
        if ((start == null || start.isEmpty()) && (end == null || end.isEmpty())) {
            return true;
        }
        long startMs = parseWindow(start);
        long endMs = parseWindow(end);
        if (startMs > 0 && nowMillis < startMs) {
            return false;
        }
        if (endMs > 0 && nowMillis > endMs) {
            return false;
        }
        return true;
    }

    /** 当前生效（未被限时窗口排除）的全部奖池名称。 */
    public List<String> getActivePoolNames() {
        long now = System.currentTimeMillis();
        List<String> result = new ArrayList<>();
        for (String name : getPoolNames()) {
            if (isPoolActive(name, now)) {
                result.add(name);
            }
        }
        return result;
    }

    /**
     * 奖池限时状态：active（生效中）/ ended（已结束）/ upcoming（未开始）。
     * 未配置时间窗口的奖池恒为 active。
     */
    public String getPoolStatus(String name) {
        ConfigurationSection sec = pools.getConfigurationSection("pools." + name);
        if (sec == null) {
            return "active";
        }
        String start = sec.getString("start", "");
        String end = sec.getString("end", "");
        if ((start == null || start.isEmpty()) && (end == null || end.isEmpty())) {
            return "active";
        }
        long now = System.currentTimeMillis();
        long startMs = parseWindow(start);
        long endMs = parseWindow(end);
        if (endMs > 0 && now > endMs) {
            return "ended";
        }
        if (startMs > 0 && now < startMs) {
            return "upcoming";
        }
        return "active";
    }

    /** 解析 yyyy-MM-dd HH:mm 时间窗口；解析失败返回 -1（视为不限制该端点）。 */
    private long parseWindow(String s) {
        if (s == null || s.isEmpty()) {
            return -1;
        }
        try {
            java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm");
            fmt.setLenient(false);
            return fmt.parse(s.trim()).getTime();
        } catch (Exception e) {
            plugin.getLogger().warning("[" + POOLS_FILE + "] 限时奖池时间解析失败: " + s);
            return -1;
        }
    }

    // ================================================================
    //  抽奖算法（委托给纯逻辑工具，便于测试）
    // ================================================================

    /**
     * 依据权重随机抽取一个奖项；奖池为空时返回 null。
     */
    public RewardDef rollReward(List<RewardDef> pool) {
        return LotteryMath.roll(pool, new Random());
    }

    // ================================================================
    //  音效与动画效果
    // ================================================================

    // ================================================================
    //  特效：具名库 + 场景挂载 + 原子解析（v8）
    // ================================================================

    /** effects.yml（特效库）原始配置。 */
    public FileConfiguration rawEffects() {
        return effects;
    }

    /**
     * 解析某个奖池在某个场景下应当播放的原子特效列表。
     *
     * <p>优先级（每个场景独立判断，命中即停止）：</p>
     * <ol>
     *   <li>池块内显式声明了 {@code effects.<场景>} → 用它（{@code []} 表示该池静默）；</li>
     *   <li>否则取 effects.yml 的 {@code defaults.<场景>}；</li>
     *   <li>都没有则返回空列表（静默）。</li>
     * </ol>
     *
     * <p>池内声明是「整场景替换」，不与默认列表合并，避免改全局影响所有池。</p>
     *
     * @param pool  奖池名；null / 空串视作默认池
     * @param scene 场景名：draw / claim / big-win
     */
    public List<EffectSpec> getSceneEffects(String pool, String scene) {
        if (scene == null || scene.isEmpty()) {
            return Collections.emptyList();
        }
        String poolName = resolvePoolName(pool);
        String cacheKey = poolName + "|" + scene;
        List<EffectSpec> cached = effectCache.get(cacheKey);
        if (cached != null) {
            return cached;
        }
        List<EffectSpec> resolved = resolveSceneEffects(poolName, scene);
        effectCache.put(cacheKey, resolved);
        return resolved;
    }

    private List<EffectSpec> resolveSceneEffects(String poolName, String scene) {
        ConfigurationSection block = pools.getConfigurationSection("pools." + poolName);
        String poolPath = "effects." + scene;
        // 池内显式声明优先：contains 对空列表同样返回 true，因此 [] 能表达「本池静默」
        if (block != null && block.contains(poolPath)) {
            return compileList(block.getList(poolPath),
                    "pools.yml 池「" + poolName + "」的 effects." + scene);
        }
        List<?> defaults = effects.getList("defaults." + scene);
        if (defaults != null) {
            return compileList(defaults, "effects.yml 的 defaults." + scene);
        }
        return Collections.emptyList();
    }

    /** 把配置里的列表编译成原子特效列表；引用失败只告警不中断。 */
    private List<EffectSpec> compileList(List<?> raw, String source) {
        List<EffectSpec> out = new ArrayList<>();
        if (raw == null || raw.isEmpty()) {
            return out;
        }
        for (Object item : raw) {
            compileItem(item, source, out, new ArrayList<String>());
        }
        int titles = 0;
        for (EffectSpec spec : out) {
            if (spec.kind == EffectSpec.Kind.TITLE) {
                titles++;
            }
        }
        if (titles > 1) {
            plugin.getLogger().warning("[特效] " + source + " 声明了 " + titles
                    + " 个标题；sendTitle 会互相覆盖，仅列表最后一条生效");
        }
        return out;
    }

    private void compileItem(Object item, String source, List<EffectSpec> out, List<String> chain) {
        if (item == null) {
            return;
        }
        // 字符串 = 引用 presets.<名称>
        if (item instanceof String) {
            applyPreset(((String) item).trim(), source, out, chain, null);
            return;
        }
        // 映射 = 内联书写；带 preset 键时先展开被引用条目，再用本映射覆盖同名字段
        Map<String, Object> map = toMap(item);
        if (map == null) {
            plugin.getLogger().warning("[特效] " + source + " 存在无法识别的条目: " + item);
            return;
        }
        Object ref = map.get("preset");
        if (ref != null && !String.valueOf(ref).trim().isEmpty()) {
            applyPreset(String.valueOf(ref).trim(), source, out, chain, map);
        } else {
            emit(map, out, source);
        }
    }

    private void applyPreset(String name, String source, List<EffectSpec> out,
                             List<String> chain, Map<String, Object> override) {
        if (name.isEmpty()) {
            return;
        }
        if (chain.contains(name)) {
            plugin.getLogger().warning("[特效] " + source + " 的 preset 引用形成循环: "
                    + chain + " -> " + name);
            return;
        }
        ConfigurationSection preset = effects.getConfigurationSection("presets." + name);
        if (preset == null) {
            plugin.getLogger().warning("[特效] " + source + " 引用了不存在的 preset: " + name);
            return;
        }
        Map<String, Object> merged = toMap(preset);
        if (merged == null) {
            return;
        }
        if (override != null) {
            for (Map.Entry<String, Object> entry : override.entrySet()) {
                if (!"preset".equals(entry.getKey())) {
                    merged.put(entry.getKey(), entry.getValue());
                }
            }
        }
        // preset 自身还可以再引用另一个 preset（允许嵌套，出现环时中断）
        Object nested = merged.get("preset");
        if (nested != null && !String.valueOf(nested).trim().isEmpty()) {
            chain.add(name);
            applyPreset(String.valueOf(nested).trim(), source, out, chain, merged);
            return;
        }
        emit(merged, out, source);
    }

    /** 把一个条目展开成 0~N 个原子特效：音效 / 粒子 / 标题彼此独立。 */
    private void emit(Map<String, Object> map, List<EffectSpec> out, String source) {
        // ---------- 音效 ----------
        String sound = str(map.get("sound"));
        if (!sound.isEmpty() && !isDisabled(map, "enabled")) {
            out.add(EffectSpec.sound(sound,
                    (float) dbl(map.get("volume"), 1.0),
                    (float) dbl(map.get("pitch"), 1.0)));
        }

        // ---------- 粒子 ----------
        // 新写法：particle: NAME；兼容旧写法 packets/particles 段内的 type
        Map<String, Object> particles = map.get("particles") == null
                ? null : toMap(map.get("particles"));
        if (particles != null && !isDisabled(particles, "enabled")) {
            String type = str(particles.get("type"));
            if (type.isEmpty()) {
                type = str(particles.get("particle"));
            }
            if (!type.isEmpty()) {
                out.add(EffectSpec.particle(type,
                        Math.max(0, (int) dbl(particles.get("count"), 15)),
                        dbl(particles.get("offset-x"), 0.5),
                        dbl(particles.get("offset-y"), 1.0),
                        dbl(particles.get("offset-z"), 0.5),
                        dbl(particles.get("extra"), 0.1)));
            }
        }
        String particle = str(map.get("particle"));
        if (!particle.isEmpty()) {
            out.add(EffectSpec.particle(particle,
                    Math.max(0, (int) dbl(map.get("count"), 15)),
                    dbl(map.get("offset-x"), 0.5),
                    dbl(map.get("offset-y"), 1.0),
                    dbl(map.get("offset-z"), 0.5),
                    dbl(map.get("extra"), 0.1)));
        }

        // ---------- 标题 ----------
        String title = str(map.get("title"));
        if (!title.isEmpty() && !isDisabled(map, "title-enabled")) {
            out.add(EffectSpec.title(title,
                    str(map.get("subtitle")),
                    Math.max(0, (int) dbl(map.get("fade-in"), 10)),
                    Math.max(0, (int) dbl(map.get("stay"), 40)),
                    Math.max(0, (int) dbl(map.get("fade-out"), 10))));
        }
    }

    /** 把 ConfigurationSection 或 Map 统一转成可读字典；无法识别返回 null。 */
    private static Map<String, Object> toMap(Object raw) {
        if (raw instanceof ConfigurationSection) {
            return new LinkedHashMap<>(((ConfigurationSection) raw).getValues(false));
        }
        if (raw instanceof Map) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) raw).entrySet()) {
                out.put(String.valueOf(entry.getKey()), entry.getValue());
            }
            return out;
        }
        return null;
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private static double dbl(Object value, double fallback) {
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        if (value != null) {
            try {
                return Double.parseDouble(String.valueOf(value).trim());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    /** enabled / title-enabled 显式为 false 时视为关闭该子效果。 */
    private static boolean isDisabled(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean) {
            return !((Boolean) value);
        }
        return "false".equalsIgnoreCase(String.valueOf(value).trim());
    }
}
