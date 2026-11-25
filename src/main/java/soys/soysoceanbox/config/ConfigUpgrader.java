package soys.soysoceanbox.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 配置文件自动升级工具（纯逻辑，不依赖 Bukkit/插件，便于单元测试）。
 * <p>
 * 当磁盘上的用户配置版本低于目标版本时，将 jar 内置默认配置中「用户缺失」的键
 * 合并进用户配置，并升级 {@code config-version}；用户已存在的键与值一律保留，
 * 不会覆盖。列表型键（如奖池）仅在用户完全缺失该键时整体复制，不做逐项拼接，
 * 以避免破坏用户已有的列表结构。
 * </p>
 */
public final class ConfigUpgrader {

    private ConfigUpgrader() {
    }

    /**
     * 将默认配置中用户缺失的键合并到用户配置，并把版本号提升到 targetVersion。
     *
     * @param user         用户当前配置（会被就地修改）
     * @param defaults     jar 内置的默认配置（目标版本）
     * @param targetVersion 期望的配置版本号
     * @return 是否发生了任何变更（调用方据此决定是否落盘）
     */
    public static boolean mergeDefaults(FileConfiguration user, FileConfiguration defaults, int targetVersion) {
        boolean changed = false;
        for (String key : defaults.getKeys(true)) {
            // 奖池已独立到 pools.yml：规则文件的升级绝不能把 pools 段补回来，
            // 否则每次 reload 都会往 lottery.yml 写回一份空奖池、并与 pools.yml 分叉。
            if ("pools".equals(key) || key.startsWith("pools.")) {
                continue;
            }
            if (defaults.isConfigurationSection(key)) {
                continue;
            }
            // 列表型键：用户缺失时整体复制；存在则保留用户版本
            if (defaults.isList(key)) {
                if (!user.contains(key)) {
                    user.set(key, defaults.get(key));
                    changed = true;
                }
                continue;
            }
            // 列表内部的叶子键由上面的整体复制处理，跳过以免逐条注入破坏结构
            String parent = parentPath(key);
            if (parent != null && (defaults.isList(parent) || user.isList(parent))) {
                continue;
            }
            // 标量键：用户缺失时补默认值
            if (!user.contains(key)) {
                user.set(key, defaults.get(key));
                changed = true;
            }
        }
        if (user.getInt("config-version", 0) < targetVersion) {
            user.set("config-version", targetVersion);
            changed = true;
        }
        return changed;
    }

    private static String parentPath(String key) {
        int idx = key.lastIndexOf('.');
        return idx <= 0 ? null : key.substring(0, idx);
    }

    /**
     * v5 → v6 结构迁移：把 {@code pools.<名称>} 的旧「奖项裸列表」自动包裹为配置块。
     * <pre>
     *   pools.default: [奖项, 奖项]
     *      ↓
     *   pools.default:
     *     enabled: true
     *     start: ''
     *     end: ''
     *     rewards: [奖项, 奖项]
     * </pre>
     * 已经是配置块（含 rewards）的奖池保持不变，仅补齐缺失的 enabled/start/end。
     * 奖项内容、奖项 id 与玩家数据均不改变。
     *
     * @return 是否发生了结构变更（调用方据此决定是否落盘）
     */
    public static boolean migratePoolsV6(FileConfiguration user) {
        ConfigurationSection pools = user.getConfigurationSection("pools");
        if (pools == null) {
            return false;
        }
        boolean changed = false;
        for (String name : new ArrayList<>(pools.getKeys(false))) {
            String path = "pools." + name;
            if (user.isList(path)) {
                // 旧结构：奖项裸列表 → 取出、清空、重建为配置块
                List<?> rewards = user.getList(path);
                user.set(path, null);
                ConfigurationSection block = user.createSection(path);
                block.set("enabled", true);
                block.set("start", "");
                block.set("end", "");
                block.set("rewards", rewards);
                changed = true;
            } else if (user.isConfigurationSection(path)) {
                ConfigurationSection block = user.getConfigurationSection(path);
                if (!block.contains("enabled")) {
                    block.set("enabled", true);
                    changed = true;
                }
                if (!block.contains("start")) {
                    block.set("start", "");
                    changed = true;
                }
                if (!block.contains("end")) {
                    block.set("end", "");
                    changed = true;
                }
            }
        }
        return changed;
    }

    // ================================================================
    //  v6 → v7：抽奖行为规则下沉到每个奖池
    // ================================================================

    /**
     * 把 lottery.yml 中属于「单个奖池」的全局规则复制进 pools.yml 的每个奖池，
     * 再从 lottery.yml 删除这些键。仅补池内缺失的项，池里已配置的值原样保留。
     * <pre>
     *   旧（全局单例）                新（每池自洽）
     *   cooldown-seconds       →     pools.&lt;名称&gt;.cooldown-seconds
     *   cost / require         →     pools.&lt;名称&gt;.cost / require
     *   limits / pity          →     pools.&lt;名称&gt;.limits / pity
     *   broadcast-*            →     pools.&lt;名称&gt;.broadcast
     * </pre>
     *
     * @param rules lottery.yml 当前内容（会被就地修改：删除已下沉的键）
     * @param pools pools.yml 当前内容（会被就地修改：写入每池规则）
     * @return 是否发生变更（调用方据此决定落盘）
     */
    public static boolean migrateRulesV7(FileConfiguration rules, FileConfiguration pools) {
        if (rules == null || pools == null) {
            return false;
        }
        ConfigurationSection section = pools.getConfigurationSection("pools");
        if (section == null) {
            return false;
        }
        boolean legacyPresent = rules.contains("cooldown-seconds")
                || rules.contains("cost")
                || rules.contains("require")
                || rules.contains("limits")
                || rules.contains("pity")
                || rules.contains("broadcast-big-win")
                || rules.contains("broadcast-below-weight");
        boolean changed = false;
        for (String name : new ArrayList<>(section.getKeys(false))) {
            ConfigurationSection block = pools.getConfigurationSection("pools." + name);
            if (block == null) {
                continue;
            }
            changed |= fillIfMissing(block, "cooldown-seconds",
                    rules.contains("cooldown-seconds") ? rules.get("cooldown-seconds") : 3);
            changed |= fillIfMissing(block, "cost", legacyCost(rules));
            changed |= fillIfMissing(block, "require", legacyRequire(rules));
            changed |= fillIfMissing(block, "limits", legacyLimits(rules));
            changed |= fillIfMissing(block, "pity", legacyPity(rules));
            changed |= fillIfMissing(block, "broadcast", legacyBroadcast(rules));
        }
        if (legacyPresent) {
            rules.set("cooldown-seconds", null);
            rules.set("cost", null);
            rules.set("require", null);
            rules.set("limits", null);
            rules.set("pity", null);
            rules.set("broadcast-big-win", null);
            rules.set("broadcast-below-weight", null);
            changed = true;
        }
        return changed;
    }

    private static boolean fillIfMissing(ConfigurationSection block, String key, Object value) {
        if (block.contains(key) || value == null) {
            return false;
        }
        block.set(key, value);
        return true;
    }

    private static Map<String, Object> legacyCost(FileConfiguration rules) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("enabled", rules.getBoolean("cost.enabled", false));
        m.put("type", rules.getString("cost.type", "points"));
        m.put("amount", rules.getDouble("cost.amount", 100.0));
        return m;
    }

    private static Map<String, Object> legacyRequire(FileConfiguration rules) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("permission", rules.getString("require.permission", ""));
        m.put("level", Math.max(0, rules.getInt("require.level", 0)));
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("material", rules.getString("require.item.material", ""));
        item.put("amount", Math.max(1, rules.getInt("require.item.amount", 1)));
        m.put("item", item);
        return m;
    }

    private static Map<String, Object> legacyLimits(FileConfiguration rules) {
        Map<String, Object> m = new LinkedHashMap<>();
        Map<String, Object> daily = new LinkedHashMap<>();
        daily.put("enabled", rules.getBoolean("limits.daily.enabled", false));
        daily.put("amount", Math.max(0, rules.getInt("limits.daily.amount", 50)));
        m.put("daily", daily);
        Map<String, Object> weekly = new LinkedHashMap<>();
        weekly.put("enabled", rules.getBoolean("limits.weekly.enabled", false));
        weekly.put("amount", Math.max(0, rules.getInt("limits.weekly.amount", 200)));
        m.put("weekly", weekly);
        return m;
    }

    private static Map<String, Object> legacyPity(FileConfiguration rules) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("enabled", rules.getBoolean("pity.enabled", false));
        m.put("after", Math.max(1, rules.getInt("pity.after", 50)));
        List<Map<String, Object>> entries = new ArrayList<>();
        for (Object o : safeList(rules, "pity.pool")) {
            String id = null;
            int weight = 1;
            if (o instanceof String) {
                id = (String) o;
            } else if (o instanceof ConfigurationSection) {
                ConfigurationSection s = (ConfigurationSection) o;
                id = s.getString("id");
                weight = s.getInt("weight", 1);
            } else if (o instanceof Map) {
                Map<?, ?> raw = (Map<?, ?>) o;
                Object idObj = raw.get("id");
                if (idObj != null) {
                    id = String.valueOf(idObj);
                }
                Object wObj = raw.get("weight");
                if (wObj instanceof Number) {
                    weight = ((Number) wObj).intValue();
                }
            }
            if (id != null && !id.isEmpty()) {
                Map<String, Object> entry = new LinkedHashMap<>();
                entry.put("id", id);
                entry.put("weight", Math.max(1, weight));
                entries.add(entry);
            }
        }
        m.put("pool", entries);
        return m;
    }

    private static Map<String, Object> legacyBroadcast(FileConfiguration rules) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("enabled", rules.getBoolean("broadcast-big-win", true));
        m.put("below-weight", rules.getInt("broadcast-below-weight", 15));
        return m;
    }

    private static List<?> safeList(FileConfiguration cfg, String key) {
        List<?> list = cfg.getList(key);
        return list == null ? new ArrayList<>() : list;
    }

    // ================================================================
    //  v7 → v8：effects 从 lottery.yml 独立到 effects.yml
    // ================================================================

    /**
     * 把 lottery.yml 里旧的扁平 {@code effects} 段转换成 effects.yml 的
     * 「具名条目 + 场景挂载列表」结构，再从 lottery.yml 删除该段。
     *
     * <pre>
     *   旧（扁平，单效果）                    新（具名库 + 列表叠加）
     *   effects.draw.sound               →   presets.draw_sound
     *   effects.draw.particles.*         →   presets.draw_particles
     *   effects.claim.*                  →   presets.claim_sound
     *   effects.big-win.title/subtitle   →   presets.bigwin_title
     *   effects.big-win.sound            →   presets.bigwin_sound
     *   （隐含的「每个场景一条」）        →   defaults.&lt;场景&gt;: [ 条目名, ... ]
     * </pre>
     *
     * <p>只补 effects.yml 缺失的 presets / defaults，用户已有内容一律保留，
     * 因此重复执行是幂等的。</p>
     *
     * @param rules   lottery.yml 当前内容（会被就地修改：删除 effects 段）
     * @param effects effects.yml 当前内容（会被就地修改：写入 presets + defaults）
     * @return 是否发生变更（调用方据此决定落盘）
     */
    public static boolean migrateEffectsV8(FileConfiguration rules, FileConfiguration effects) {
        if (rules == null || effects == null) {
            return false;
        }
        ConfigurationSection legacy = rules.getConfigurationSection("effects");
        if (legacy == null) {
            return false;
        }

        // ---------- 具名条目：逐字段搬运用户真实配置，不写死默认值 ----------
        String drawSound = str(legacy.getString("draw.sound"));
        if (!drawSound.isEmpty()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("sound", drawSound);
            m.put("volume", legacy.getDouble("draw.volume", 1.0));
            m.put("pitch", legacy.getDouble("draw.pitch", 1.0));
            writeIfMissing(effects, "presets.draw_sound", m);
        }

        boolean drawParticlesEnabled = legacy.getBoolean("draw.particles.enabled", true);
        String drawParticleType = str(legacy.getString("draw.particles.type"));
        if (drawParticlesEnabled && !drawParticleType.isEmpty()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("particle", drawParticleType);
            m.put("count", Math.max(0, legacy.getInt("draw.particles.count", 15)));
            m.put("offset-x", legacy.getDouble("draw.particles.offset-x", 0.5));
            m.put("offset-y", legacy.getDouble("draw.particles.offset-y", 1.0));
            m.put("offset-z", legacy.getDouble("draw.particles.offset-z", 0.5));
            m.put("extra", legacy.getDouble("draw.particles.extra", 0.1));
            writeIfMissing(effects, "presets.draw_particles", m);
        }

        String claimSound = str(legacy.getString("claim.sound"));
        if (!claimSound.isEmpty()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("sound", claimSound);
            m.put("volume", legacy.getDouble("claim.volume", 1.0));
            m.put("pitch", legacy.getDouble("claim.pitch", 1.2));
            writeIfMissing(effects, "presets.claim_sound", m);
        }

        boolean bigWinTitleEnabled = legacy.getBoolean("big-win.title-enabled", true);
        String bigWinTitle = str(legacy.getString("big-win.title"));
        if (bigWinTitleEnabled && !bigWinTitle.isEmpty()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("title", bigWinTitle);
            m.put("subtitle", str(legacy.getString("big-win.subtitle")));
            m.put("fade-in", Math.max(0, legacy.getInt("big-win.fade-in", 10)));
            m.put("stay", Math.max(0, legacy.getInt("big-win.stay", 40)));
            m.put("fade-out", Math.max(0, legacy.getInt("big-win.fade-out", 10)));
            writeIfMissing(effects, "presets.bigwin_title", m);
        }

        String bigWinSound = str(legacy.getString("big-win.sound"));
        if (!bigWinSound.isEmpty()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("sound", bigWinSound);
            m.put("volume", legacy.getDouble("big-win.volume", 1.0));
            m.put("pitch", legacy.getDouble("big-win.pitch", 0.8));
            writeIfMissing(effects, "presets.bigwin_sound", m);
        }

        // ---------- 场景挂载：等价还原旧版「每个场景播一条」的行为 ----------
        List<String> draw = new ArrayList<>();
        if (!drawSound.isEmpty()) {
            draw.add("draw_sound");
        }
        if (drawParticlesEnabled && !drawParticleType.isEmpty()) {
            draw.add("draw_particles");
        }
        writeDefaultListIfMissing(effects, "defaults.draw", draw);

        List<String> claim = new ArrayList<>();
        if (!claimSound.isEmpty()) {
            claim.add("claim_sound");
        }
        writeDefaultListIfMissing(effects, "defaults.claim", claim);

        List<String> bigWin = new ArrayList<>();
        if (bigWinTitleEnabled && !bigWinTitle.isEmpty()) {
            bigWin.add("bigwin_title");
        }
        // 旧逻辑：big-win.sound 为空时回退抽奖音效，这里等价还原成再挂一条抽奖音效
        if (!bigWinSound.isEmpty()) {
            bigWin.add("bigwin_sound");
        } else if (!drawSound.isEmpty()) {
            bigWin.add("draw_sound");
        }
        writeDefaultListIfMissing(effects, "defaults.big-win", bigWin);

        // ---------- 从 lottery.yml 删掉旧段 ----------
        rules.set("effects", null);
        return true;
    }

    private static String str(String value) {
        return value == null ? "" : value.trim();
    }

    private static void writeIfMissing(FileConfiguration cfg, String path, Object value) {
        if (!cfg.contains(path)) {
            cfg.set(path, value);
        }
    }

    /** 空列表不视为「已配置」：迁移时若默认列表为空则不需要写入。 */
    private static void writeDefaultListIfMissing(FileConfiguration cfg, String path, List<String> list) {
        if (!list.isEmpty() && !cfg.contains(path)) {
            cfg.set(path, list);
        }
    }
}
