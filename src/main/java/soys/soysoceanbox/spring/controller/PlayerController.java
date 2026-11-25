package soys.soysoceanbox.spring.controller;

import com.github.cocosoys.mc.soyshttpovermc.annotations.ApiName;
import com.github.cocosoys.mc.soyshttpovermc.annotations.ApiPublic;
import com.github.cocosoys.mc.soyshttpovermc.annotations.GetMapping;
import com.github.cocosoys.mc.soyshttpovermc.annotations.PathVariable;
import com.github.cocosoys.mc.soyshttpovermc.annotations.PostMapping;
import com.github.cocosoys.mc.soyshttpovermc.annotations.RequestBody;
import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import com.github.cocosoys.mc.soyshttpovermc.web.ApiRequestContext;
import soys.soysoceanbox.spring.service.IPlayerLotteryService;

/**
 * 玩家侧抽奖控制器（用户中心 Hypixel 风格页面）。
 *
 * <p>只做接口声明与抽象调用，业务逻辑集中在 {@code spring.impl.PlayerLotteryServiceImpl}。
 * 端点路径与重构前 {@code web.OceanBoxController} 完全一致：</p>
 * <ul>
 *   <li>{@code GET  /view/pools}          展示用奖池（仅启用且在生效窗口）</li>
 *   <li>{@code GET  /player/state}        当前玩家待领取 / 计数 / 保底 / 冷却</li>
 *   <li>{@code POST /player/draw/{pool}}  玩家抽奖（body: times 次数）</li>
 *   <li>{@code POST /player/claim}        领取待领取奖励（body: target，默认 all）</li>
 * </ul>
 */
public class PlayerController {

    private final IPlayerLotteryService service;

    public PlayerController(IPlayerLotteryService service) {
        this.service = service;
    }

    @ApiName("展示奖池")
    @ApiPublic
    @GetMapping("/view/pools")
    public AjaxResult viewPools() {
        return service.viewPools();
    }

    @ApiName("玩家抽奖状态")
    @ApiPublic
    @GetMapping("/player/state")
    public AjaxResult playerState(ApiRequestContext ctx) {
        return service.playerState(ctx);
    }

    @ApiName("玩家抽奖")
    @ApiPublic
    @PostMapping("/player/draw/{pool}")
    public AjaxResult playerDraw(ApiRequestContext ctx,
                                 @PathVariable(name = "pool") String pool,
                                 @RequestBody String body) {
        return service.playerDraw(ctx, pool, body);
    }

    @ApiName("玩家领取奖励")
    @ApiPublic
    @PostMapping("/player/claim")
    public AjaxResult playerClaim(ApiRequestContext ctx, @RequestBody String body) {
        return service.playerClaim(ctx, body);
    }
}
