package soys.soysoceanbox.spring.impl;

import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import com.github.cocosoys.mc.soyshttpovermc.web.ApiRequestContext;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import soys.soysoceanbox.SOYSOceanBox;
import soys.soysoceanbox.lottery.LotteryPlayer;
import soys.soysoceanbox.lottery.RewardDef;
import soys.soysoceanbox.spring.entity.vo.AdminDrawVO;
import soys.soysoceanbox.spring.entity.vo.DrawResultVO;
import soys.soysoceanbox.spring.entity.vo.PityEntryVO;
import soys.soysoceanbox.spring.entity.vo.PoolConfigVO;
import soys.soysoceanbox.spring.entity.vo.PoolDetailVO;
import soys.soysoceanbox.spring.entity.vo.PoolRowVO;
import soys.soysoceanbox.spring.entity.vo.PoolRulesVO;
import soys.soysoceanbox.spring.entity.vo.PoolToggleVO;
import soys.soysoceanbox.spring.entity.vo.RecordRowVO;
import soys.soysoceanbox.spring.entity.vo.RecordsDataVO;
import soys.soysoceanbox.spring.entity.vo.RewardVO;
import soys.soysoceanbox.spring.service.IPoolAdminService;
import soys.soysoceanbox.spring.util.DrawResultMapper;
import soys.soysoceanbox.spring.util.Sync;
import soys.soysoceanbox.spring.util.WebTypeUtils;
import soys.soysoceanbox.util.Messages;
import soys.soysoceanbox.util.Placeholders;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 奖池管理 / 管理操作 Service 实现：业务逻辑（pools.yml 读写）集中于此。
 *
 * <p>「事务」= 代抽/发放/重置等 Bukkit 主线程操作用 {@link Sync#run} 包裹；保存类
 * （savePool/savePoolConfig/togglePool/savePoolConfig）以 {@link #savePools}
 * 「写文件 + reload」作为原子边界。鉴权由控制器层 {@code @ApiPermission} 框架门统一完成。</p>
 */
public class PoolAdminServiceImpl implements IPoolAdminService {

    private final SOYSOceanBox plugin;

    public PoolAdminServiceImpl(SOYSOceanBox plugin) {
        this.plugin = plugin;
    }

    /** 统一的「奖池不存在」返回，避免同一文案散落多处。 */
    private static String poolNotFound(String pool) {
        return Messages.t("web.pool.not-found", "奖池不存在: {pool}",
                Placeholders.of("pool", pool).build());
    }

    /** 统一的「缺少玩家名」返回。 */
    private static String playerRequired() {
        return Messages.t("web.admin.player-required", "请指定玩家名");
    }

    @Override
    public AjaxResult listPools(ApiRequestContext ctx) {
        List<PoolRowVO> out = new ArrayList<>();
        for (String name : plugin.getLotteryConfig().getPoolNames()) {
            ConfigurationSection block = plugin.getLotteryConfig().rawPools()
                    .getConfigurationSection("pools." + name);
            PoolRowVO row = new PoolRowVO();
            row.setName(name);
            row.setEnabled(plugin.getLotteryConfig().isPoolEnabled(name));
            row.setStatus(plugin.getLotteryConfig().getPoolStatus(name));
            row.setStart(block == null ? "" : block.getString("start", ""));
            row.setEnd(block == null ? "" : block.getString("end", ""));
            row.setRewardsCount(plugin.getLotteryConfig().getRewardPool(name).size());
            out.add(row);
        }
        return AjaxResult.success(out);
    }

    @Override
    public AjaxResult getPool(ApiRequestContext ctx, String pool) {

        if (!poolExists(pool)) {
            return AjaxResult.notFound(poolNotFound(pool));
        }
        return AjaxResult.success(poolDetail(pool));
    }

    @Override
    public AjaxResult savePool(ApiRequestContext ctx, String pool, String body) {

        if (!poolExists(pool)) {
            return AjaxResult.notFound(poolNotFound(pool));
        }
        Map<String, Object> payload = WebTypeUtils.parse(body);
        try {
            YamlConfiguration y = poolsYaml();
            String base = "pools." + pool;
            if (payload.containsKey("rewards")) {
                Object rewards = payload.get("rewards");
                y.set(base + ".rewards", rewards instanceof List ? rewards : new ArrayList<>());
            }
            if (payload.containsKey("enabled")) {
                y.set(base + ".enabled", payload.get("enabled"));
            }
            if (payload.containsKey("start")) {
                y.set(base + ".start", WebTypeUtils.str(payload.get("start")));
            }
            if (payload.containsKey("end")) {
                y.set(base + ".end", WebTypeUtils.str(payload.get("end")));
            }
            // v7：每池行为规则与奖项一起保存
            if (payload.get("rules") instanceof Map) {
                writeRules(y, base, (Map<?, ?>) payload.get("rules"));
            }
            savePools(y);
            return AjaxResult.success(Messages.t("web.pool.saved", "已保存奖池 {pool}",
                    Placeholders.of("pool", pool).build()));
        } catch (Exception e) {
            return AjaxResult.error(Messages.t("web.pool.save-error", "保存失败: {error}",
                    Placeholders.of("error", String.valueOf(e.getMessage())).build()));
        }
    }

    @Override
    public AjaxResult getPoolConfig(ApiRequestContext ctx, String pool) {

        if (!poolExists(pool)) {
            return AjaxResult.notFound(poolNotFound(pool));
        }
        ConfigurationSection block = plugin.getLotteryConfig().rawPools()
                .getConfigurationSection("pools." + pool);
        PoolConfigVO vo = new PoolConfigVO();
        vo.setName(pool);
        vo.setEnabled(plugin.getLotteryConfig().isPoolEnabled(pool));
        vo.setStart(block == null ? "" : block.getString("start", ""));
        vo.setEnd(block == null ? "" : block.getString("end", ""));
        vo.setStatus(plugin.getLotteryConfig().getPoolStatus(pool));
        vo.setRules(rulesOf(pool));
        return AjaxResult.success(vo);
    }

    @Override
    public AjaxResult savePoolConfig(ApiRequestContext ctx, String pool, String body) {

        if (!poolExists(pool)) {
            return AjaxResult.notFound(poolNotFound(pool));
        }
        Map<String, Object> payload = WebTypeUtils.parse(body);
        try {
            YamlConfiguration y = poolsYaml();
            String base = "pools." + pool;
            if (payload.containsKey("enabled")) {
                y.set(base + ".enabled", payload.get("enabled"));
            }
            if (payload.containsKey("start")) {
                y.set(base + ".start", WebTypeUtils.str(payload.get("start")));
            }
            if (payload.containsKey("end")) {
                y.set(base + ".end", WebTypeUtils.str(payload.get("end")));
            }
            // v7：每池行为规则随池一起保存
            if (payload.get("rules") instanceof Map) {
                writeRules(y, base, (Map<?, ?>) payload.get("rules"));
            }
            savePools(y);
            return AjaxResult.success(Messages.t("web.pool.rules-saved", "已保存奖池 {pool} 规则",
                    Placeholders.of("pool", pool).build()));
        } catch (Exception e) {
            return AjaxResult.error(Messages.t("web.pool.rules-save-error", "保存规则失败: {error}",
                    Placeholders.of("error", String.valueOf(e.getMessage())).build()));
        }
    }

    @Override
    public AjaxResult togglePool(ApiRequestContext ctx, String pool) {

        if (!poolExists(pool)) {
            return AjaxResult.notFound(poolNotFound(pool));
        }
        boolean now = !plugin.getLotteryConfig().isPoolEnabled(pool);
        try {
            YamlConfiguration y = poolsYaml();
            y.set("pools." + pool + ".enabled", now);
            savePools(y);
            PoolToggleVO data = new PoolToggleVO();
            data.setEnabled(now);
            return AjaxResult.success(
                    now
                            ? Messages.t("web.pool.enabled", "已启用奖池 {pool}",
                                    Placeholders.of("pool", pool).build())
                            : Messages.t("web.pool.disabled", "已禁用奖池 {pool}",
                                    Placeholders.of("pool", pool).build()),
                    data);
        } catch (Exception e) {
            return AjaxResult.error(Messages.t("web.pool.toggle-error", "切换失败: {error}",
                    Placeholders.of("error", String.valueOf(e.getMessage())).build()));
        }
    }

    @Override
    public AjaxResult drawFor(ApiRequestContext ctx, String pool, String body) {

        if (!poolExists(pool)) {
            return AjaxResult.notFound(poolNotFound(pool));
        }
        Map<String, Object> payload = WebTypeUtils.parse(body);
        String target = WebTypeUtils.str(payload.get("player"));
        if (target == null || target.isEmpty()) {
            return AjaxResult.error(playerRequired());
        }
        int maxTimes = plugin.getLotteryConfig().getMaxDrawTimes();
        int times = Math.max(1, Math.min(maxTimes, WebTypeUtils.toInt(payload.get("times"), 1)));
        final int fTimes = times;
        List<DrawResultVO> results = new ArrayList<>();
        try {
            Sync.run(plugin, () -> {
                Player t = Bukkit.getPlayerExact(target);
                if (t == null) {
                    results.add(DrawResultMapper.fail(Messages.t("web.admin.player-offline-draw",
                            "玩家不在线，无法代抽: {player}",
                            Placeholders.of("player", target).build())));
                    return null;
                }
                plugin.getLotteryManager().switchPool(t, pool, true);
                for (int i = 0; i < fTimes; i++) {
                    DrawResultVO d = DrawResultMapper.toVO(plugin.getLotteryManager().draw(t));
                    results.add(d);
                    if (!d.isOk()) {
                        break;
                    }
                }
                return null;
            });
        } catch (Exception e) {
            return AjaxResult.error(Messages.t("web.admin.draw-error", "代抽异常: {error}",
                    Placeholders.of("error", String.valueOf(e.getMessage())).build()));
        }
        AdminDrawVO data = new AdminDrawVO();
        data.setPlayer(target);
        data.setResults(results);
        return AjaxResult.success(Messages.t("web.admin.draw-done", "已为 {player} 抽奖",
                Placeholders.of("player", target).build()), data);
    }

    @Override
    public AjaxResult giveFor(ApiRequestContext ctx, String pool, String body) {

        if (!poolExists(pool)) {
            return AjaxResult.notFound(poolNotFound(pool));
        }
        Map<String, Object> payload = WebTypeUtils.parse(body);
        String target = WebTypeUtils.str(payload.get("player"));
        if (target == null || target.isEmpty()) {
            return AjaxResult.error(playerRequired());
        }
        String rewardId = WebTypeUtils.str(payload.get("rewardId"));
        Object rewardRaw = payload.get("reward");

        final RewardDef[] defHolder = new RewardDef[1];
        if (rewardId != null && !rewardId.isEmpty()) {
            defHolder[0] = findReward(pool, rewardId);
            if (defHolder[0] == null) {
                return AjaxResult.error(Messages.t("web.pool.reward-not-found",
                        "奖池 {pool} 中不存在奖项: {reward}",
                        Placeholders.of("pool", pool).and("reward", rewardId).build()));
            }
        } else if (rewardRaw instanceof Map) {
            defHolder[0] = buildRewardFromMap((Map<?, ?>) rewardRaw);
            if (defHolder[0] == null) {
                return AjaxResult.error(Messages.t("web.admin.reward-invalid", "物品信息无效，无法发放"));
            }
        } else {
            return AjaxResult.error(Messages.t("web.admin.reward-required",
                    "请指定 rewardId 或 reward 物品信息"));
        }

        final String fTarget = target;
        String error;
        try {
            error = Sync.run(plugin, () -> {
                Player t = Bukkit.getPlayerExact(fTarget);
                if (t == null) {
                    return Messages.t("web.admin.player-offline-give", "玩家不在线，无法发放: {player}",
                            Placeholders.of("player", fTarget).build());
                }
                return plugin.getLotteryManager().giveDirect(t, defHolder[0]);
            });
        } catch (Exception e) {
            return AjaxResult.error(Messages.t("web.admin.give-error", "发放异常: {error}",
                    Placeholders.of("error", String.valueOf(e.getMessage())).build()));
        }
        if (error != null) {
            return AjaxResult.error(error);
        }
        return AjaxResult.success(Messages.t("web.admin.give-done", "已向 {player} 直接发放: {reward}",
                Placeholders.of("player", target)
                        .and("reward", String.valueOf(defHolder[0].getDisplay())).build()));
    }

    @Override
    public AjaxResult resetFor(ApiRequestContext ctx, String pool, String body) {

        if (!poolExists(pool)) {
            return AjaxResult.notFound(poolNotFound(pool));
        }
        Map<String, Object> payload = WebTypeUtils.parse(body);
        String target = WebTypeUtils.str(payload.get("player"));
        if (target == null || target.isEmpty()) {
            return AjaxResult.error(playerRequired());
        }
        List<String> scopes = WebTypeUtils.toStringList(payload.get("scopes"));
        if (scopes.isEmpty()) {
            scopes = Collections.singletonList("all");
        }
        final String fTarget = target;
        final List<String> fScopes = scopes;
        List<String> done;
        try {
            done = Sync.run(plugin, () -> {
                Player t = Bukkit.getPlayerExact(fTarget);
                if (t == null) {
                    return null;
                }
                return plugin.getLotteryManager().resetPlayer(t, fScopes);
            });
        } catch (Exception e) {
            return AjaxResult.error(Messages.t("web.admin.reset-error", "重置异常: {error}",
                    Placeholders.of("error", String.valueOf(e.getMessage())).build()));
        }
        if (done == null) {
            return AjaxResult.error(Messages.t("web.admin.player-offline-reset",
                    "玩家不在线，无法重置: {player}",
                    Placeholders.of("player", target).build()));
        }
        return AjaxResult.success(Messages.t("web.admin.reset-done", "已重置 {player} 的：{scopes}",
                Placeholders.of("player", target)
                        .and("scopes", String.join("、", done)).build()));
    }

    @Override
    public AjaxResult poolRecords(ApiRequestContext ctx, String pool) {

        List<RecordRowVO> rows = new ArrayList<>();
        for (LotteryPlayer lp : plugin.getStorageManager().getAllPlayersSafe()) {
            for (LotteryPlayer.WinRecord w : lp.getHistory()) {
                if (pool.equals(w.pool)) {
                    RecordRowVO row = new RecordRowVO();
                    row.setTime(w.time);
                    row.setName(lp.getName());
                    row.setUuid(lp.getUuid().toString());
                    row.setPool(w.pool);
                    row.setReward(w.display);
                    rows.add(row);
                }
            }
        }
        rows.sort(Comparator.comparingLong(RecordRowVO::getTime).reversed());
        RecordsDataVO data = new RecordsDataVO();
        data.setPool(pool);
        data.setTotal(rows.size());
        data.setRecords(rows);
        return AjaxResult.success(data);
    }

    // ================================================================
    //  组装 / 持久化（鉴权由控制器 @ApiPermission 框架门完成；自旧控制器私有方法迁入）
    // ================================================================

    private boolean poolExists(String name) {
        return plugin.getLotteryConfig().getPoolNames().contains(name);
    }

    private RewardDef findReward(String pool, String id) {
        for (RewardDef def : plugin.getLotteryConfig().getRewardPool(pool)) {
            if (id.equals(def.getId())) {
                return def;
            }
        }
        return null;
    }

    /** 从前端物品 Map 构造奖项（背包拷贝 / 编辑器），补齐 type/weight/id 默认值。 */
    private static RewardDef buildRewardFromMap(Map<?, ?> raw) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (Map.Entry<?, ?> e : raw.entrySet()) {
            m.put(String.valueOf(e.getKey()), e.getValue());
        }
        if (!m.containsKey("type")) {
            m.put("type", "ITEM");
        }
        if (!m.containsKey("weight")) {
            m.put("weight", 1);
        }
        if (!m.containsKey("id")) {
            m.put("id", "web_give_" + System.currentTimeMillis());
        }
        return RewardDef.fromMap(m);
    }

    private PoolDetailVO poolDetail(String name) {
        ConfigurationSection block = plugin.getLotteryConfig().rawPools()
                .getConfigurationSection("pools." + name);
        PoolDetailVO vo = new PoolDetailVO();
        vo.setName(name);
        vo.setEnabled(plugin.getLotteryConfig().isPoolEnabled(name));
        vo.setStart(block == null ? "" : block.getString("start", ""));
        vo.setEnd(block == null ? "" : block.getString("end", ""));
        vo.setStatus(plugin.getLotteryConfig().getPoolStatus(name));
        vo.setRewards(rewardList(name));
        vo.setRules(rulesOf(name));
        return vo;
    }

    private List<RewardVO> rewardList(String name) {
        List<RewardVO> out = new ArrayList<>();
        for (RewardDef def : plugin.getLotteryConfig().getRewardPool(name)) {
            out.add(RewardVO.fromRewardDef(def));
        }
        return out;
    }

    // ================================================================
    //  v7：每池行为规则的读取与写入
    // ================================================================

    /** 从 pools.yml 的该池配置块读出规则，组装为扁平 VO。 */
    private PoolRulesVO rulesOf(String name) {
        PoolRulesVO vo = new PoolRulesVO();
        ConfigurationSection b = plugin.getLotteryConfig().rawPools()
                .getConfigurationSection("pools." + name);
        if (b == null) {
            return vo;
        }
        vo.setCooldownSeconds(b.getInt("cooldown-seconds", 3));
        vo.setCostEnabled(b.getBoolean("cost.enabled", false));
        vo.setCostType(b.getString("cost.type", "points"));
        vo.setCostAmount(b.getDouble("cost.amount", 0));
        vo.setRequirePermission(b.getString("require.permission", ""));
        vo.setRequireLevel(b.getInt("require.level", 0));
        vo.setRequireMaterial(b.getString("require.item.material", ""));
        vo.setRequireAmount(b.getInt("require.item.amount", 1));
        vo.setDailyLimitEnabled(b.getBoolean("limits.daily.enabled", false));
        vo.setDailyLimitAmount(b.getInt("limits.daily.amount", 0));
        vo.setWeeklyLimitEnabled(b.getBoolean("limits.weekly.enabled", false));
        vo.setWeeklyLimitAmount(b.getInt("limits.weekly.amount", 0));
        vo.setPityEnabled(b.getBoolean("pity.enabled", false));
        vo.setPityAfter(b.getInt("pity.after", 50));
        vo.setBroadcastEnabled(b.getBoolean("broadcast.enabled", false));
        vo.setBroadcastBelowWeight(b.getInt("broadcast.below-weight", 0));

        List<PityEntryVO> pity = new ArrayList<>();
        List<?> raw = b.getList("pity.pool");
        if (raw != null) {
            for (Object o : raw) {
                if (o instanceof String) {
                    pity.add(new PityEntryVO((String) o, 1));
                } else if (o instanceof ConfigurationSection) {
                    ConfigurationSection s = (ConfigurationSection) o;
                    String id = s.getString("id");
                    if (id != null && !id.isEmpty()) {
                        pity.add(new PityEntryVO(id, s.getInt("weight", 1)));
                    }
                } else if (o instanceof Map) {
                    Map<?, ?> m = (Map<?, ?>) o;
                    String id = WebTypeUtils.str(m.get("id"));
                    if (id != null && !id.isEmpty()) {
                        pity.add(new PityEntryVO(id, toInt(m.get("weight"), 1)));
                    }
                }
            }
        }
        vo.setPityPool(pity);
        return vo;
    }

    /** 把前端提交的扁平规则写进 pools.yml 对应键（只覆盖提交过的字段）。 */
    private void writeRules(YamlConfiguration y, String base, Map<?, ?> rules) {
        if (rules == null || rules.isEmpty()) {
            return;
        }
        if (rules.containsKey("cooldownSeconds")) {
            y.set(base + ".cooldown-seconds", Math.max(0, toInt(rules.get("cooldownSeconds"), 3)));
        }
        if (rules.containsKey("costEnabled")) {
            y.set(base + ".cost.enabled", toBool(rules.get("costEnabled"), false));
        }
        if (rules.containsKey("costType")) {
            y.set(base + ".cost.type", WebTypeUtils.str(rules.get("costType")));
        }
        if (rules.containsKey("costAmount")) {
            y.set(base + ".cost.amount", Math.max(0.0, toDouble(rules.get("costAmount"), 0.0)));
        }
        if (rules.containsKey("requirePermission")) {
            y.set(base + ".require.permission", WebTypeUtils.str(rules.get("requirePermission")));
        }
        if (rules.containsKey("requireLevel")) {
            y.set(base + ".require.level", Math.max(0, toInt(rules.get("requireLevel"), 0)));
        }
        if (rules.containsKey("requireMaterial")) {
            y.set(base + ".require.item.material", WebTypeUtils.str(rules.get("requireMaterial")));
        }
        if (rules.containsKey("requireAmount")) {
            y.set(base + ".require.item.amount", Math.max(1, toInt(rules.get("requireAmount"), 1)));
        }
        if (rules.containsKey("dailyLimitEnabled")) {
            y.set(base + ".limits.daily.enabled", toBool(rules.get("dailyLimitEnabled"), false));
        }
        if (rules.containsKey("dailyLimitAmount")) {
            y.set(base + ".limits.daily.amount", Math.max(0, toInt(rules.get("dailyLimitAmount"), 0)));
        }
        if (rules.containsKey("weeklyLimitEnabled")) {
            y.set(base + ".limits.weekly.enabled", toBool(rules.get("weeklyLimitEnabled"), false));
        }
        if (rules.containsKey("weeklyLimitAmount")) {
            y.set(base + ".limits.weekly.amount", Math.max(0, toInt(rules.get("weeklyLimitAmount"), 0)));
        }
        if (rules.containsKey("pityEnabled")) {
            y.set(base + ".pity.enabled", toBool(rules.get("pityEnabled"), false));
        }
        if (rules.containsKey("pityAfter")) {
            y.set(base + ".pity.after", Math.max(1, toInt(rules.get("pityAfter"), 50)));
        }
        if (rules.containsKey("pityPool")) {
            y.set(base + ".pity.pool", normalizePityPool(rules.get("pityPool")));
        }
        if (rules.containsKey("broadcastEnabled")) {
            y.set(base + ".broadcast.enabled", toBool(rules.get("broadcastEnabled"), false));
        }
        if (rules.containsKey("broadcastBelowWeight")) {
            y.set(base + ".broadcast.below-weight", Math.max(0, toInt(rules.get("broadcastBelowWeight"), 0)));
        }
    }

    /** 把前端的保底池（字符串或 {id,weight}）规范成 pools.yml 的带权重列表。 */
    private List<Map<String, Object>> normalizePityPool(Object raw) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (!(raw instanceof List)) {
            return out;
        }
        for (Object item : (List<?>) raw) {
            String id = null;
            int weight = 1;
            if (item instanceof Map) {
                Map<?, ?> m = (Map<?, ?>) item;
                id = WebTypeUtils.str(m.get("id"));
                weight = Math.max(1, toInt(m.get("weight"), 1));
            } else if (item instanceof String) {
                id = (String) item;
            }
            if (id == null || id.isEmpty()) {
                continue;
            }
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", id);
            entry.put("weight", weight);
            out.add(entry);
        }
        return out;
    }

    private static int toInt(Object value, int fallback) {
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        if (value != null) {
            try {
                return (int) Double.parseDouble(String.valueOf(value).trim());
            } catch (NumberFormatException ignored) {
                // 非法数字按默认值
            }
        }
        return fallback;
    }

    private static double toDouble(Object value, double fallback) {
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        if (value != null) {
            try {
                return Double.parseDouble(String.valueOf(value).trim());
            } catch (NumberFormatException ignored) {
                // 非法数字按默认值
            }
        }
        return fallback;
    }

    private static boolean toBool(Object value, boolean fallback) {
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        if (value instanceof Number) {
            return ((Number) value).intValue() != 0;
        }
        if (value != null) {
            String s = String.valueOf(value).trim().toLowerCase();
            if ("true".equals(s) || "1".equals(s) || "yes".equals(s) || "on".equals(s)) {
                return true;
            }
            if ("false".equals(s) || "0".equals(s) || "no".equals(s) || "off".equals(s)) {
                return false;
            }
        }
        return fallback;
    }

    private YamlConfiguration poolsYaml() {
        FileConfiguration c = plugin.getLotteryConfig().rawPools();
        return c instanceof YamlConfiguration
                ? (YamlConfiguration) c : new YamlConfiguration();
    }

    /** 保存 pools.yml 并只重载奖池，使抽奖逻辑立即使用新奖池（原子边界）。 */
    private void savePools(YamlConfiguration y) throws Exception {
        y.save(new File(plugin.getDataFolder(), "pools.yml"));
        plugin.getLotteryConfig().reloadPools();
    }
}
