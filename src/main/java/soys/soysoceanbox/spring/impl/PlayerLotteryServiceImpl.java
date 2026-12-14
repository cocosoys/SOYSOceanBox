package soys.soysoceanbox.spring.impl;

import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import com.github.cocosoys.mc.soyshttpovermc.web.ApiRequestContext;
import org.bukkit.entity.Player;
import soys.soysoceanbox.SOYSOceanBox;
import soys.soysoceanbox.lottery.LotteryManager;
import soys.soysoceanbox.lottery.LotteryPlayer;
import soys.soysoceanbox.lottery.PendingReward;
import soys.soysoceanbox.lottery.RewardDef;
import soys.soysoceanbox.spring.entity.vo.ClaimResultVO;
import soys.soysoceanbox.spring.entity.vo.CostViewVO;
import soys.soysoceanbox.spring.entity.vo.DrawResultVO;
import soys.soysoceanbox.spring.entity.vo.LimitVO;
import soys.soysoceanbox.spring.entity.vo.PlayerDrawVO;
import soys.soysoceanbox.spring.entity.vo.PlayerStateVO;
import soys.soysoceanbox.spring.entity.vo.PendingRewardVO;
import soys.soysoceanbox.spring.entity.vo.PoolListViewVO;
import soys.soysoceanbox.spring.entity.vo.PoolViewVO;
import soys.soysoceanbox.spring.entity.vo.RewardVO;
import soys.soysoceanbox.spring.service.IPlayerLotteryService;
import soys.soysoceanbox.spring.util.DrawResultMapper;
import soys.soysoceanbox.spring.util.Sync;
import soys.soysoceanbox.spring.util.WebTypeUtils;
import soys.soysoceanbox.util.Messages;
import soys.soysoceanbox.util.Placeholders;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 玩家侧抽奖 Service 实现：业务逻辑集中于此，控制器只调用接口方法。
 *
 * <p>「事务」= 抽奖/领取等 Bukkit 主线程操作用 {@link Sync#run} 包裹（主线程同步边界）；
 * 返回数据一律实体化为 VO，不出现临时 Map 组装。取代旧 {@code OceanBoxController} 中
 * 内联的抽奖/领取逻辑与 {@code LotteryManagerHack}。</p>
 */
public class PlayerLotteryServiceImpl implements IPlayerLotteryService {

    private final SOYSOceanBox plugin;

    public PlayerLotteryServiceImpl(SOYSOceanBox plugin) {
        this.plugin = plugin;
    }

    @Override
    public AjaxResult viewPools() {
        // v7：消耗与限额按池独立。顶部字段保留但取默认池的值作为参考，
        // 每池自身也带上自己的 cost，前端可按池展示。
        String defaultPool = plugin.getLotteryConfig().getDefaultPoolName();
        List<PoolViewVO> pools = new ArrayList<>();
        for (String name : plugin.getLotteryConfig().getActivePoolNames()) {
            pools.add(poolView(name));
        }
        PoolListViewVO data = new PoolListViewVO();
        data.setDefaultPool(defaultPool);
        data.setCostEnabled(plugin.getLotteryConfig().isCostEnabled(defaultPool));
        CostViewVO cost = new CostViewVO();
        cost.setType(plugin.getLotteryConfig().getCostType(defaultPool));
        cost.setAmount(plugin.getLotteryConfig().getCostAmount(defaultPool));
        data.setCost(cost);
        data.setPools(pools);
        return AjaxResult.success(data);
    }

    @Override
    public AjaxResult playerState(ApiRequestContext ctx) {
        PlayerStateVO vo = new PlayerStateVO();
        String name = ctx.getPlayerName();
        vo.setName(name);
        Player online = name == null ? null : ctx.getSyncPlayer();
        if (online != null) {
            LotteryPlayer lp = plugin.getLotteryManager().getOrLoad(online);
            fillPlayerState(vo, lp, online);
        }
        return AjaxResult.success(vo);
    }

    @Override
    public AjaxResult playerDraw(ApiRequestContext ctx, String pool, String body) {
        String name = ctx.getPlayerName();
        if (name == null || name.isEmpty()) {
            return AjaxResult.unauthorized(Messages.t("web.player.not-logged-draw", "请先登录后再抽奖"));
        }
        Player player = ctx.getSyncPlayer();
        if (player == null) {
            return AjaxResult.forbidden(
                    Messages.t("web.player.offline-draw", "请进入服务器后再抽奖（当前角色不在线）"));
        }
        Map<String, Object> payload = WebTypeUtils.parse(body);
        int maxTimes = plugin.getLotteryConfig().getMaxDrawTimes();
        int times = Math.max(1, Math.min(maxTimes, WebTypeUtils.toInt(payload.get("times"), 1)));

        List<DrawResultVO> results = new ArrayList<>();
        try {
            Sync.run(plugin, () -> {
                if (pool != null && !pool.isEmpty()) {
                    String sw = plugin.getLotteryManager().switchPool(player, pool, false);
                    if (sw != null) {
                        results.add(DrawResultMapper.fail(sw));
                        return null;
                    }
                }
                for (int i = 0; i < times; i++) {
                    DrawResultVO d = DrawResultMapper.toVO(plugin.getLotteryManager().draw(player));
                    results.add(d);
                    if (!d.isOk()) {
                        break;
                    }
                }
                return null;
            });
        } catch (Exception e) {
            return AjaxResult.error(Messages.t("web.player.draw-error", "抽奖异常: {error}",
                    Placeholders.of("error", String.valueOf(e.getMessage())).build()));
        }

        PlayerDrawVO data = new PlayerDrawVO();
        data.setResults(results);
        return AjaxResult.success(data);
    }

    @Override
    public AjaxResult playerClaim(ApiRequestContext ctx, String body) {
        String name = ctx.getPlayerName();
        if (name == null || name.isEmpty()) {
            return AjaxResult.unauthorized(Messages.t("web.player.not-logged-claim", "请先登录后再领取"));
        }
        Player player = ctx.getSyncPlayer();
        if (player == null) {
            return AjaxResult.forbidden(
                    Messages.t("web.player.offline-claim", "请进入服务器后再领取（当前角色不在线）"));
        }
        Map<String, Object> payload = WebTypeUtils.parse(body);
        String target = WebTypeUtils.str(payload.get("target"));
        if (target == null || target.isEmpty()) {
            target = "all";
        }
        final String fTarget = target;
        ClaimResultVO data;
        try {
            LotteryManager.ClaimResult cr = Sync.run(plugin,
                    () -> plugin.getLotteryManager().claim(player, fTarget));
            data = ClaimResultVO.from(cr);
        } catch (Exception e) {
            return AjaxResult.error(Messages.t("web.player.claim-error", "领取异常: {error}",
                    Placeholders.of("error", String.valueOf(e.getMessage())).build()));
        }
        String msg = Messages.t("web.player.claim-summary", "已领取 {claimed} 项{partial}{failed}",
                Placeholders.of("claimed", String.valueOf(data.getClaimed()))
                        .and("partial", data.getPartial() > 0
                                ? "，" + data.getPartial() + " 项因背包不足部分发放" : "")
                        .and("failed", data.getFailed() > 0
                                ? "，失败 " + data.getFailed() + " 项" : "").build());
        return AjaxResult.success(msg, data);
    }

    // ================================================================
    //  内部组装（返回 VO，不出现临时 Map）
    // ================================================================

    private void fillPlayerState(PlayerStateVO vo, LotteryPlayer lp, Player player) {
        LotteryManager manager = plugin.getLotteryManager();
        String active = lp.getActivePool();
        String pool = active == null || active.isEmpty()
                ? plugin.getLotteryConfig().getDefaultPoolName() : active;
        vo.setActivePool(pool);
        vo.setTotalDraws(lp.getTotalDraws());

        // 真实余额：Vault 金币 + PlayerPoints 点券。任一经济组件缺失或查询异常时
        // 对应字段保持 null（JSON 经 NON_NULL 裁掉），前端降级为「--」，不返回假数值。
        try {
            if (manager.getEconomy() != null) {
                vo.setMoney(manager.getEconomy().getBalance(player));
            }
        } catch (Exception ignored) {
            // 经济插件查询失败不影响抽奖状态主体返回
        }
        try {
            if (manager.getPointsApi() != null) {
                vo.setPoints(manager.getPointsApi().look(player.getUniqueId()));
            }
        } catch (Exception ignored) {
            // 点券查询失败同上
        }

        List<PendingRewardVO> pending = new ArrayList<>();
        for (PendingReward r : lp.getPending()) {
            pending.add(PendingRewardVO.from(r));
        }
        vo.setPending(pending);
        // v7：以下状态全部按「玩家当前生效奖池」输出。
        // total 为该池配置上限（日/周 amount、保底 after）；未启用时为 null。
        boolean dailyOn = plugin.getLotteryConfig().isDailyLimitEnabled(pool);
        boolean weeklyOn = plugin.getLotteryConfig().isWeeklyLimitEnabled(pool);
        boolean pityOn = plugin.getLotteryConfig().isPityEnabled(pool);
        vo.setCooldownRemaining(manager.getCooldownRemainingMillis(lp, pool));
        vo.setDaily(limit(dailyOn,
                manager.getDailyRemaining(lp, pool),
                dailyOn ? plugin.getLotteryConfig().getDailyLimit(pool) : null));
        vo.setWeekly(limit(weeklyOn,
                manager.getWeeklyRemaining(lp, pool),
                weeklyOn ? plugin.getLotteryConfig().getWeeklyLimit(pool) : null));
        vo.setPity(limit(pityOn,
                manager.getPityRemaining(lp, pool),
                pityOn ? plugin.getLotteryConfig().getPityAfter(pool) : null));
    }

    private LimitVO limit(boolean enabled, int remaining, Integer total) {
        LimitVO vo = new LimitVO();
        vo.setEnabled(enabled);
        vo.setRemaining(remaining);
        vo.setTotal(total);
        return vo;
    }

    private PoolViewVO poolView(String name) {
        PoolViewVO vo = new PoolViewVO();
        vo.setName(name);
        vo.setRewards(rewardList(name));
        vo.setCostEnabled(plugin.getLotteryConfig().isCostEnabled(name));
        CostViewVO cost = new CostViewVO();
        cost.setType(plugin.getLotteryConfig().getCostType(name));
        cost.setAmount(plugin.getLotteryConfig().getCostAmount(name));
        vo.setCost(cost);
        return vo;
    }

    private List<RewardVO> rewardList(String name) {
        List<RewardVO> out = new ArrayList<>();
        for (RewardDef def : plugin.getLotteryConfig().getRewardPool(name)) {
            out.add(RewardVO.fromRewardDef(def));
        }
        return out;
    }
}
