package soys.soysoceanbox.spring.service;

import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import com.github.cocosoys.mc.soyshttpovermc.web.ApiRequestContext;

/**
 * 系统 Service 接口（ERP 后台：概览、日志、背包、在线玩家）。
 *
 * <p>v7 起「抽奖全局设置」端点已移除：冷却 / 消耗 / 条件 / 限额 / 保底 / 广播
 * 都下沉到 pools.yml 的每个奖池，由「礼包列表」页逐池维护。</p>
 */
public interface ISystemAdminService {

    /** 概览统计（在线 / 存档玩家 / 奖池 / 总抽 / 总待领 / 主存储）。 */
    AjaxResult overview(ApiRequestContext ctx);

    /** 全服最近中奖汇总 + 服务器日志相关行。 */
    AjaxResult getLogs(ApiRequestContext ctx);

    /** 当前管理员背包（拷贝物品）。 */
    AjaxResult getInventory(ApiRequestContext ctx);

    /** 在线玩家列表。 */
    AjaxResult onlinePlayers(ApiRequestContext ctx);
}
