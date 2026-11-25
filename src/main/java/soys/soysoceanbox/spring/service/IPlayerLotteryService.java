package soys.soysoceanbox.spring.service;

import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import com.github.cocosoys.mc.soyshttpovermc.web.ApiRequestContext;

/**
 * 玩家侧抽奖 Service 接口（用户中心 Hypixel 风格页面）。
 *
 * <p>控制器 {@code PlayerController} 只做接口声明与抽象调用，业务逻辑集中在
 * {@code spring.impl.PlayerLotteryServiceImpl}。返回数据一律实体化为 VO。</p>
 */
public interface IPlayerLotteryService {

    /** 展示用奖池（仅启用且在生效窗口）+ 默认奖池 + 消耗。 */
    AjaxResult viewPools();

    /** 当前凭证玩家的抽奖状态（待领取 / 计数 / 保底 / 冷却）；离线仅返回 name。 */
    AjaxResult playerState(ApiRequestContext ctx);

    /**
     * 玩家抽奖（可指定奖池、次数）。
     *
     * @param pool 目标奖池名（空 = 用玩家当前奖池）
     * @param body 请求体 JSON（times 次数，1..10）
     */
    AjaxResult playerDraw(ApiRequestContext ctx, String pool, String body);

    /**
     * 领取待领取奖励。
     *
     * @param body 请求体 JSON（target，默认 all）
     */
    AjaxResult playerClaim(ApiRequestContext ctx, String body);
}
