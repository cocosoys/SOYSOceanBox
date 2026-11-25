package soys.soysoceanbox.spring.controller;

import com.github.cocosoys.mc.soyshttpovermc.annotations.ApiName;
import com.github.cocosoys.mc.soyshttpovermc.annotations.ApiPermission;
import com.github.cocosoys.mc.soyshttpovermc.annotations.GetMapping;
import com.github.cocosoys.mc.soyshttpovermc.annotations.PathVariable;
import com.github.cocosoys.mc.soyshttpovermc.annotations.PostMapping;
import com.github.cocosoys.mc.soyshttpovermc.annotations.PutMapping;
import com.github.cocosoys.mc.soyshttpovermc.annotations.RequestBody;
import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import com.github.cocosoys.mc.soyshttpovermc.web.ApiRequestContext;
import soys.soysoceanbox.spring.service.IPoolAdminService;

/**
 * 奖池管理控制器（ERP 后台：奖池配置、代抽、发放、重置、记录）。
 *
 * <p>只做接口声明与抽象调用，业务逻辑（pools.yml 读写）集中在
 * {@code spring.impl.PoolAdminServiceImpl}。鉴权统一走框架权限门（{@code @ApiPermission}
 * 节点 soysoceanbox:erp:pools:*），不再在 service 层手写在线 OP 检查。端点路径与重构前一致：</p>
 * <ul>
 *   <li>{@code GET  /admin/pools}                    奖池列表</li>
 *   <li>{@code GET  /admin/pools/{pool}}             奖池完整配置（含奖项）</li>
 *   <li>{@code PUT  /admin/pools/{pool}}             保存奖池与奖项（礼品配置）</li>
 *   <li>{@code GET  /admin/pools/{pool}/config}      奖池规则（启停 / 限时窗口）</li>
 *   <li>{@code PUT  /admin/pools/{pool}/config}      保存奖池规则</li>
 *   <li>{@code POST /admin/pools/{pool}/toggle}      启用 / 禁用</li>
 *   <li>{@code POST /admin/pools/{pool}/draw}        代在线玩家抽奖</li>
 *   <li>{@code POST /admin/pools/{pool}/give}        直接发放奖项（绕过待领取）</li>
 *   <li>{@code POST /admin/pools/{pool}/reset}       重置玩家数据</li>
 *   <li>{@code GET  /admin/pools/{pool}/records}     该奖池中奖记录</li>
 * </ul>
 */
public class AdminController {

    private final IPoolAdminService service;

    public AdminController(IPoolAdminService service) {
        this.service = service;
    }

    @ApiName("奖池列表")
    @ApiPermission("soysoceanbox:erp:pools:list")
    @GetMapping("/admin/pools")
    public AjaxResult listPools(ApiRequestContext ctx) {
        return service.listPools(ctx);
    }

    @ApiName("奖池完整配置")
    @ApiPermission("soysoceanbox:erp:pools:list")
    @GetMapping("/admin/pools/{pool}")
    public AjaxResult getPool(ApiRequestContext ctx,
                              @PathVariable(name = "pool") String pool) {
        return service.getPool(ctx, pool);
    }

    @ApiName("保存奖池与奖项")
    @ApiPermission("soysoceanbox:erp:pools:edit")
    @PutMapping("/admin/pools/{pool}")
    public AjaxResult savePool(ApiRequestContext ctx,
                               @PathVariable(name = "pool") String pool,
                               @RequestBody String body) {
        return service.savePool(ctx, pool, body);
    }

    @ApiName("读取奖池规则")
    @ApiPermission("soysoceanbox:erp:pools:list")
    @GetMapping("/admin/pools/{pool}/config")
    public AjaxResult getPoolConfig(ApiRequestContext ctx,
                                    @PathVariable(name = "pool") String pool) {
        return service.getPoolConfig(ctx, pool);
    }

    @ApiName("保存奖池规则")
    @ApiPermission("soysoceanbox:erp:pools:edit")
    @PutMapping("/admin/pools/{pool}/config")
    public AjaxResult savePoolConfig(ApiRequestContext ctx,
                                     @PathVariable(name = "pool") String pool,
                                     @RequestBody String body) {
        return service.savePoolConfig(ctx, pool, body);
    }

    @ApiName("启用/禁用奖池")
    @ApiPermission("soysoceanbox:erp:pools:edit")
    @PostMapping("/admin/pools/{pool}/toggle")
    public AjaxResult togglePool(ApiRequestContext ctx,
                                 @PathVariable(name = "pool") String pool) {
        return service.togglePool(ctx, pool);
    }

    @ApiName("代玩家抽奖")
    @ApiPermission("soysoceanbox:erp:pools:draw")
    @PostMapping("/admin/pools/{pool}/draw")
    public AjaxResult drawFor(ApiRequestContext ctx,
                              @PathVariable(name = "pool") String pool,
                              @RequestBody String body) {
        return service.drawFor(ctx, pool, body);
    }

    @ApiName("直接发放奖项")
    @ApiPermission("soysoceanbox:erp:pools:give")
    @PostMapping("/admin/pools/{pool}/give")
    public AjaxResult giveFor(ApiRequestContext ctx,
                              @PathVariable(name = "pool") String pool,
                              @RequestBody String body) {
        return service.giveFor(ctx, pool, body);
    }

    @ApiName("重置玩家数据")
    @ApiPermission("soysoceanbox:erp:pools:reset")
    @PostMapping("/admin/pools/{pool}/reset")
    public AjaxResult resetFor(ApiRequestContext ctx,
                               @PathVariable(name = "pool") String pool,
                               @RequestBody String body) {
        return service.resetFor(ctx, pool, body);
    }

    @ApiName("奖池中奖记录")
    @ApiPermission("soysoceanbox:erp:pools:list")
    @GetMapping("/admin/pools/{pool}/records")
    public AjaxResult poolRecords(ApiRequestContext ctx,
                                  @PathVariable(name = "pool") String pool) {
        return service.poolRecords(ctx, pool);
    }
}
