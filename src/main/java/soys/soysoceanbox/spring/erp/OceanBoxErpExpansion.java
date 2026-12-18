package soys.soysoceanbox.spring.erp;

import com.github.cocosoys.mc.mcerp.ErpMenus;
import com.github.cocosoys.mc.mcerp.McerpExpansion;
import com.github.cocosoys.mc.soyshttpovermc.api.SoysHttpOverMcApi;
import org.bukkit.plugin.Plugin;
import soys.soysoceanbox.SOYSOceanBox;
import soys.soysoceanbox.spring.controller.AdminController;
import soys.soysoceanbox.spring.controller.OceanBoxConfigController;
import soys.soysoceanbox.spring.controller.SystemController;
import soys.soysoceanbox.spring.impl.OceanBoxConfigServiceImpl;
import soys.soysoceanbox.spring.impl.PoolAdminServiceImpl;
import soys.soysoceanbox.spring.impl.SystemAdminServiceImpl;

import java.util.ArrayList;
import java.util.List;

/**
 * SOYSOceanBox 的 MCERP 模块扩展（identifier {@code SOYSOceanBox-ERP}）。
 *
 * <p>为什么要与 {@link soys.soysoceanbox.spring.OceanBoxExpansion} 分开：</p>
 * <ul>
 *   <li>MCERP 判定"是否 ERP 模块"的唯一条件是 {@code obj instanceof McerpExpansion}，
 *       而负责页面托管与玩家端点的 {@code OceanBoxExpansion} 继承的是
 *       {@code SoysExpansion}（框架直系子类），永远进不了 ERP 索引；</li>
 *   <li>identifier 与插件名分开后，网关注册表 key、页面 tag、ERP 模块 id、控制台路由、
 *       pageDirRoot 目录段各自独立，不再由同一个字符串兼任六种身份；</li>
 *   <li>MCERP 未安装时主类不会实例化本类，因此 MCERP 只作为 softdepend。</li>
 * </ul>
 *
 * <p><b>页面归属</b>：dist 由 {@code OceanBoxExpansion} 按 owner 插件名托管在
 * {@code /web/plugins/SOYSOceanBox}；框架默认的 {@code pageRoot()} 取 identifier，会得到
 * {@code /web/plugins/SOYSOceanBox-ERP}（无任何插件托管），故覆写为 owner 插件名。</p>
 *
 * <p><b>菜单 URL</b>：默认 pageDirRoot = {@code pageRoot + "/" + NameSafe.path("SOYSOceanBox-ERP")}
 * = {@code /web/plugins/SOYSOceanBox/soysoceanboxerp}，与前端 context.js 派生的 moduleRoot 一致。
 * 管理 SPA 位于 dist 根、history 模式，深链经框架 SPA 回退统一指向 dist/index.html。</p>
 *
 * <p><b>扩展声明页（SOYSHTTPOverMC 1.5.2+）</b>：本类 {@code resourceRoot()=null} 不托管物理页面，
 * 但覆写的 {@link #registerDeclaredPages()} 会把 3 个 ERP 菜单页（SPA 路由，非物理文件）申报给框架，
 * 供 {@code /soyshttp pages} 检索展示；1.5.2 起即使 {@code resourceRoot()} 为空也会调用该钩子。</p>
 */
public final class OceanBoxErpExpansion extends McerpExpansion {

    private final SOYSOceanBox plugin;

    public OceanBoxErpExpansion(SOYSOceanBox plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "SOYSOceanBox-ERP";
    }

    @Override
    public String getAuthor() {
        return "SOYS";
    }

    @Override
    public String getVersion() {
        return "1.0.0";
    }

    /** ERP 侧边栏显示名（本身即顶级菜单，不要再套同名目录）。 */
    @Override
    protected String displayName() {
        return "海洋宝箱";
    }

    /** 侧边栏图标。 */
    @Override
    protected String icon() {
        return "shopping";
    }

    /** 排序保持 60。 */
    @Override
    protected int sortOrder() {
        return 60;
    }

    /** 菜单门权限（默认 OP 持有；非 OP 需显式授权）。 */
    @Override
    protected String permission() {
        return "soysoceanbox:erp:menu";
    }

    /** wujie 微前端子应用（子应用已适配 __WUJIE_MOUNT / EmptyLayout / popper 补丁）。 */
    @Override
    protected boolean wujie() {
        return true;
    }

    /** 页面 URL 前缀：覆盖为 owner 插件名，与页面托管路径（/web/plugins/SOYSOceanBox）一致。 */
    @Override
    public String pageRoot() {
        Plugin owner = getOwner();
        String name = owner == null ? (plugin == null ? "SOYSOceanBox" : plugin.getName()) : owner.getName();
        SoysHttpOverMcApi api = getApi();
        String prefix = api == null ? null : api.getToolkit().pageFullPrefix(name);
        return prefix == null || prefix.isEmpty() ? "/web/plugins/" + name : prefix;
    }

    /**
     * 菜单树：模块根下两个顶层叶子 + 一个二级目录（目录内一个三级叶子）。
     *
     * <pre>
     * 海洋宝箱 /soysoceanboxerp
     * ├─ 礼包列表  pools                    （顶层叶子，含每池规则）
     * ├─ 插件配置  config-group            （M 目录）
     * │   └─ 核心配置  config              （config.yml 可视化编辑器）
     * └─ 日志查询  logs                    （顶层叶子）
     * </pre>
     *
     * <p>「抽奖规则」叶子已于 v7 移除：冷却 / 消耗 / 条件 / 限额 / 保底 / 广播
     * 全部下沉到 pools.yml 的每个奖池，由「礼包列表」页逐池维护；
     * lottery.yml 仅剩的全局项（TTL / 历史条数 / 特效 / 默认池 / 切换开关）
     * 需直接编辑文件后 reload，不再提供界面入口。</p>
     */
    @Override
    protected ErpMenus menus() {
        return ErpMenus.create()
                .menu("pools", "礼包列表", "shopping")
                .perms("soysoceanbox:erp:pools:list")
                .orderNum(10)
                .dir("config-group", "插件配置", "setting", d -> d
                        .menu("config", "核心配置", "documentation")
                        .perms("soysoceanbox:erp:config:list")
                        .orderNum(10))
                // dir 的 lambda 结束后链式 setter 作用于目录本身（ErpMenus#dir 语义）
                .perms("soysoceanbox:erp:config:list")
                .orderNum(20)
                .menu("logs", "日志查询", "log")
                .perms("soysoceanbox:erp:system:log")
                .orderNum(30);
    }

    /**
     * 缓存的控制器实例（与注册/反注册共用同一来源，避免 reload 后重复登记）。
     * 管理端点鉴权统一走控制器上的 @ApiPermission 框架门。
     */
    private volatile List<Object> cachedControllers;

    @Override
    protected List<Object> buildControllers() {
        List<Object> list = cachedControllers;
        if (list == null) {
            synchronized (this) {
                list = cachedControllers;
                if (list == null) {
                    list = new ArrayList<>();
                    list.add(new AdminController(new PoolAdminServiceImpl(plugin)));
                    list.add(new SystemController(new SystemAdminServiceImpl(plugin)));
                    list.add(new OceanBoxConfigController(new OceanBoxConfigServiceImpl(plugin)));
                    cachedControllers = list;
                }
            }
        }
        return list;
    }

    /** 不托管页面：dist 由 OceanBoxExpansion 统一托管，避免同目录重复登记与 tag 分裂。 */
    @Override
    protected String resourceRoot() {
        return null;
    }

    /**
     * 扩展声明页（SOYSHTTPOverMC 1.5.2+）：申报本 ERP 模块的 3 个菜单落地页
     * （前端 vue-router 路由，非 dist 下的物理文件），供 {@code /soyshttp pages} 检索展示。
     *
     * <p>路径以 {@link #pageDirRoot()}（{@code /web/plugins/SOYSOceanBox/soysoceanboxerp}）为基准，
     * 与前端 {@code soysContext.moduleRoot} 及菜单 component 同源，避免手写模块目录段。
     * 目录节点 {@code /config-group} 与模块根 {@code /soysoceanboxerp} 仅作路由容器 / 重定向
     * （模块根重定向到 {@code /pools}），不单独声明。声明页仅用于展示，不参与内容伺服 / 缓存 / 权限；
     * 实际打开仍依赖 {@code OceanBoxExpansion} 的 dist 托管与 SPA 回退（{@code spaFallback=true}）。</p>
     */
    @Override
    protected void registerDeclaredPages() {
        String base = pageDirRoot();
        declarePage(base + "/pools", "礼包列表（ERP 菜单）");
        declarePage(base + "/config-group/config", "核心配置（ERP 菜单）");
        declarePage(base + "/logs", "日志查询（ERP 菜单）");
    }
}
