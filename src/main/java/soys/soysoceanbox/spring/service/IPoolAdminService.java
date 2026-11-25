package soys.soysoceanbox.spring.service;

import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import com.github.cocosoys.mc.soyshttpovermc.web.ApiRequestContext;

/**
 * 奖池管理 / 管理操作 Service 接口（ERP 后台：奖池配置、代抽、发放、重置、记录）。
 *
 * <p>控制器 {@code AdminController} 只做接口声明与抽象调用，业务逻辑（含 OP 鉴权、
 * pools.yml 读写）集中在 {@code spring.impl.PoolAdminServiceImpl}。所有方法均要求
 * 在线 OP，鉴权在 impl 内统一执行。</p>
 */
public interface IPoolAdminService {

    /** 奖池列表（含启停 / 限时窗口 / 奖项数）。 */
    AjaxResult listPools(ApiRequestContext ctx);

    /** 奖池完整配置（含奖项列表）。 */
    AjaxResult getPool(ApiRequestContext ctx, String pool);

    /** 保存奖池与奖项（body: rewards/enabled/start/end）。 */
    AjaxResult savePool(ApiRequestContext ctx, String pool, String body);

    /** 读取奖池规则（启停 / 限时窗口）。 */
    AjaxResult getPoolConfig(ApiRequestContext ctx, String pool);

    /** 保存奖池规则（body: enabled/start/end）。 */
    AjaxResult savePoolConfig(ApiRequestContext ctx, String pool, String body);

    /** 启用 / 禁用奖池（取反当前状态）。 */
    AjaxResult togglePool(ApiRequestContext ctx, String pool);

    /** 代在线玩家抽奖（body: player/times）。 */
    AjaxResult drawFor(ApiRequestContext ctx, String pool, String body);

    /** 直接发放奖项，绕过待领取（body: player + rewardId 或 reward 物品信息）。 */
    AjaxResult giveFor(ApiRequestContext ctx, String pool, String body);

    /** 重置玩家数据（body: player/scopes，默认 all）。 */
    AjaxResult resetFor(ApiRequestContext ctx, String pool, String body);

    /** 该奖池中奖记录（按时间倒序）。 */
    AjaxResult poolRecords(ApiRequestContext ctx, String pool);
}
