package soys.soysoceanbox.spring.controller;

import com.github.cocosoys.mc.soyshttpovermc.annotations.ApiName;
import com.github.cocosoys.mc.soyshttpovermc.annotations.ApiPermission;
import com.github.cocosoys.mc.soyshttpovermc.annotations.GetMapping;
import com.github.cocosoys.mc.soyshttpovermc.annotations.PutMapping;
import com.github.cocosoys.mc.soyshttpovermc.annotations.RequestBody;
import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import com.github.cocosoys.mc.soyshttpovermc.web.ApiRequestContext;
import soys.soysoceanbox.spring.service.ISystemAdminService;

/**
 * 系统控制器（ERP 后台：概览、日志、背包、在线玩家）。
 *
 * <p>只做接口声明与抽象调用，业务逻辑（latest.log 读取等）集中在
 * {@code spring.impl.SystemAdminServiceImpl}。鉴权统一走框架权限门（{@code @ApiPermission}
 * 节点 soysoceanbox:erp:system:*）。</p>
 * <ul>
 *   <li>{@code GET  /admin/overview}    概览统计</li>
 *   <li>{@code GET  /admin/logs}        中奖汇总与服务器日志</li>
 *   <li>{@code GET  /admin/inventory}   当前管理员背包（拷贝物品）</li>
 *   <li>{@code GET  /admin/players}     在线玩家列表</li>
 * </ul>
 * <p>v7 起 {@code /admin/settings}（全局抽奖规则）已移除，规则改为随奖池存放。</p>
 */
public class SystemController {

    private final ISystemAdminService service;

    public SystemController(ISystemAdminService service) {
        this.service = service;
    }

    @ApiName("概览统计")
    @ApiPermission("soysoceanbox:erp:system:list")
    @GetMapping("/admin/overview")
    public AjaxResult overview(ApiRequestContext ctx) {
        return service.overview(ctx);
    }

    @ApiName("读取日志")
    @ApiPermission("soysoceanbox:erp:system:log")
    @GetMapping("/admin/logs")
    public AjaxResult getLogs(ApiRequestContext ctx) {
        return service.getLogs(ctx);
    }

    @ApiName("读取管理员背包")
    @ApiPermission("soysoceanbox:erp:system:list")
    @GetMapping("/admin/inventory")
    public AjaxResult getInventory(ApiRequestContext ctx) {
        return service.getInventory(ctx);
    }

    @ApiName("在线玩家列表")
    @ApiPermission("soysoceanbox:erp:system:list")
    @GetMapping("/admin/players")
    public AjaxResult onlinePlayers(ApiRequestContext ctx) {
        return service.onlinePlayers(ctx);
    }
}
