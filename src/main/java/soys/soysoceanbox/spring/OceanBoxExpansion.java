package soys.soysoceanbox.spring;

import com.github.cocosoys.mc.soyshttpovermc.annotations.ApiName;
import com.github.cocosoys.mc.soyshttpovermc.annotations.GetMapping;
import com.github.cocosoys.mc.soyshttpovermc.api.SoysExpansion;
import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import soys.soysoceanbox.SOYSOceanBox;
import soys.soysoceanbox.spring.controller.PlayerController;
import soys.soysoceanbox.spring.impl.PlayerLotteryServiceImpl;

import java.util.Arrays;
import java.util.List;

/**
 * SOYSOceanBox 的 SOYSHTTPOverMC 扩展定义。
 *
 * <p>由主类在检测到 SOYSHTTPOverMC 已加载时创建并 {@link #register()}：框架自动完成
 * 玩家端点注册、{@code dist/} 页面托管（管理 SPA 根 + player/ 手写玩家页）、CORS 与卸载。</p>
 *
 * <p>分工（对齐 SOYSMyLoot）：本扩展只托管 dist 并注册玩家侧端点（含健康检查）；
 * 管理控制器（奖池/系统）由 {@code spring.erp.OceanBoxErpExpansion} 经其 buildControllers 注册，
 * 端点前缀仍按 owner 插件名统一为 /api/plugins/SOYSOceanBox。</p>
 *
 * <p>分层结构（Spring 风格约定，手写接线，不引入原生 Spring）：</p>
 * <ul>
 *   <li>{@code spring.controller}：瘦控制器，仅声明映射并纯委托 service</li>
 *   <li>{@code spring.service}：业务接口（{@code IPlayerLotteryService}）</li>
 *   <li>{@code spring.impl}：业务实现（含 {@code Sync.run} 主线程事务边界）</li>
 *   <li>{@code spring.entity.vo}：返回数据实体，杜绝临时 Map 组装</li>
 *   <li>{@code spring.util}：跨切面工具（Sync / WebTypeUtils / ItemSerializer / DrawResultMapper）</li>
 * </ul>
 *
 * <p>端点统一挂 {@code /api/plugins/SOYSOceanBox} 前缀；
 * 页面托管于 {@code /web/plugins/SOYSOceanBox}（框架按 plugin.yml 的 name 挂载，大小写敏感）。</p>
 *
 * <p>本类只负责网页能力（玩家端点 + dist 托管）；MCERP 控制台侧边栏登记见
 * {@code soys.soysoceanbox.spring.erp.OceanBoxErpExpansion}。</p>
 *
 * <p><b>扩展声明页（SOYSHTTPOverMC 1.5.2+）</b>：覆写 {@link #registerDeclaredPages()} 申报
 * 非物理文件的 SPA 路由页面（管理后台首页 {@code /index}），供 {@code /soyshttp pages} 检索展示；
 * 声明页不参与内容伺服 / 缓存 / 权限判定。</p>
 */
public final class OceanBoxExpansion extends SoysExpansion {

    private final SOYSOceanBox plugin;

    private final PlayerController playerController;

    public OceanBoxExpansion(SOYSOceanBox plugin) {
        this.plugin = plugin;
        // 手写接线：controller ← service 实现 ← plugin（框架按注解扫描注册控制器）
        this.playerController = new PlayerController(new PlayerLotteryServiceImpl(plugin));
    }

    @Override
    public String getIdentifier() {
        return "SOYSOceanBox";
    }

    @Override
    public String getAuthor() {
        return "SOYS";
    }

    @Override
    public String getVersion() {
        return "1.0.0";
    }

    /** 前端资源根：自动托管 jar 内 dist/（磁盘 plugins/SOYSOceanBox/dist 优先，支持热替换）。 */
    @Override
    protected String resourceRoot() {
        return "dist";
    }

    /**
     * 扩展声明页（SOYSHTTPOverMC 1.5.2+）：申报由前端 vue-router 承接、非物理文件的可打开页面，
     * 供 {@code /soyshttp pages} 检索展示（不参与内容伺服 / 缓存 / 权限判定）。
     *
     * <p>{@code /index}（最终 path {@code /web/plugins/SOYSOceanBox/index}）是管理后台首页：
     * 访问 {@code /web/plugins/SOYSOceanBox/} 时框架目录索引兜底跳转到
     * {@code /web/plugins/SOYSOceanBox/index}，命中 dist/index.html 后由 vue-router 渲染欢迎页
     * （{@code erp-vue} constantRoutes 的 {@code index} 路由）。</p>
     *
     * <p>玩家侧页面 {@code dist/player/index.html} 是物理文件，已随 dist 目录登记为物理条目
     * （{@code /soyshttp pages all} 可见），不重复声明。ERP 菜单页（{@code /soysoceanboxerp/*}）
     * 归属 {@link soys.soysoceanbox.spring.erp.OceanBoxErpExpansion}，由其在自身
     * {@code registerDeclaredPages()} 声明，避免两处重复维护。</p>
     */
    @Override
    protected void registerDeclaredPages() {
        declarePage("/index", "管理后台首页（ERP 欢迎页）");
    }

    /** 待注册端点：本扩展健康检查 + 玩家侧控制器（管理控制器在 ERP 扩展注册）。 */
    @Override
    protected List<Object> buildControllers() {
        return Arrays.asList(this, playerController);
    }

    /** 放开 CORS，便于网页在同源之外调用（前缀须与框架实际挂载一致：owner 插件名大小写敏感）。 */
    @Override
    protected CorsSpec[] cors() {
        return new CorsSpec[]{
                new CorsSpec("/api/plugins/SOYSOceanBox", "*",
                        "GET,POST,PUT,DELETE,OPTIONS", "*", false)
        };
    }

    @ApiName("海洋宝箱插件健康检查")
    @GetMapping("/ping")
    public AjaxResult ping() {
        return AjaxResult.success("pong");
    }
}
