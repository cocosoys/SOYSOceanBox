# SOYS core 1.5.0 → 1.5.2 升级影响分析（SOYSOceanBox）

- 分析时间：2026-12-18
- 升级对象：SOYSHTTPOverMC core（1.5.0 → 1.5.1 → 1.5.2，git `2331f53..7fad608`）；MCERP 当时为 1.5.0，同日稍后（10:38）发布 1.5.2，本插件 `mcerp.version` 随后同步 1.5.0 → 1.5.2（详见 `MCERP-1.5.2-升级影响分析.md`）。终态：`soys.version=1.5.2`、`mcerp.version=1.5.2`
- 结论：**编译依赖升级 `soys.version` 1.5.0 → 1.5.2、`mcerp.version` 1.5.0 → 1.5.2；代码仅新增 1.5.2 的「扩展声明页」覆写（4 条页面），其余零改动；公共 API 只增不减，二进制兼容、无破坏性影响**

---

## 一、结论摘要

| 维度 | 结论 |
|---|---|
| 编译依赖 | `pom.xml` 的 `soys.version` 1.5.0 → 1.5.2（system scope 指向 `SOYSHTTPOverMC-1_12-1.5.2.jar`）；`mcerp.version` 随后同步 1.5.0 → 1.5.2（MCERP 1.5.2 发布，见 `MCERP-1.5.2-升级影响分析.md`） |
| Java 代码 | 仅新增 `OceanBoxExpansion.registerDeclaredPages()`（1 条）与 `OceanBoxErpExpansion.registerDeclaredPages()`（3 条）声明页；其余代码零改动 |
| 数据存储 | 无变化（1.5.1/1.5.2 未改存储结构、未新增配置键） |
| 前端（管理端 / 玩家端） | 无需重建（契约字段不变；管理端 history 路由与 `spaFallback=true` 继续生效） |
| 权限 | 无变化 |
| 服务器联动 | 测试服 SOYSHTTPOverMC 已为 1.5.2（10:24:34 日志 `Loading SOYSHTTPOverMC v1.5.2`）；MCERP 1.5.2 已同步部署（`MCERP-1.5.2.jar`）；其它插件（SOYSHTTPOverMC-ERP 1.5.0 等）与 1.5.2 二进制兼容 |
| 声明页展示 | `/soyshttp pages`（无参）现在**只列扩展声明页**；`/soyshttp pages all` 末尾追加「扩展声明页」分区 |

---

## 二、pom 改动

```xml
- <!-- SOYS 系框架版本：core(SOYSHTTPOverMC) 与 MCERP 统一 1.5.0（2026-11 身份模型升级） -->
- <soys.version>1.5.0</soys.version>
- <mcerp.version>1.5.0</mcerp.version>
+ <!-- SOYS 系框架版本：core(SOYSHTTPOverMC) 1.5.2 与 MCERP 1.5.2（均为扩展声明页 DeclaredPage 适配版本） -->
+ <soys.version>1.5.2</soys.version>
+ <mcerp.version>1.5.2</mcerp.version>
```

依赖仍是 system scope 指向同级工程构建产物：

| 依赖 | 路径 | 字节数 |
|---|---|---|
| SOYSHTTPOverMC core | `../SOYSHTTPOverMC/core/target/SOYSHTTPOverMC-1_12-1.5.2.jar` | 5,921,456 |
| MCERP | `../MCERP/target/MCERP-1.5.2.jar` | 2,891,867 |

> 说明：`SOYSHTTPOverMC-1_12-1.5.2.jar` 原磁盘产物是 12-17 的陈旧构建（`SoysExpansion.class` 不含 `declarePage/registerDeclaredPages`），已用 HEAD（`7fad608`）重新 `mvn -pl core -am -DskipTests clean package` 重编；
> 重编后与测试服现有 `SOYSHTTPOverMC-1_12-1.5.2.jar` 逐条目 CRC/长度比对 **0 差异**（仅 zip 时间戳不同，内容一致）。

---

## 三、1.5.1 / 1.5.2 的真实变更内容（git）

提交链：`2331f53`(1.5.0) → `6a63d31`(首页三页重构) → `8f19e94`(1.5.1) → `7fad608`(1.5.2, HEAD)

### 1. 1.5.1（`8f19e94`，12-17 11:58）——上游转播相关，本插件不涉及

- `HttpUpstreamProxy`：上游转播 TLS 校验加固（新增 `UpstreamTls`），响应体超限抛结构化 502（`BodyTooLargeException`）
- `WssRelayTunnel` 精简；`SystemServiceImpl` 版本号 1.5.1

### 2. 1.5.2（`7fad608`，12-18 10:03）——三块修复 + 扩展声明页

**(1) Web 内容缓存失效（修复重新登记后仍返回旧字节）**

- `WebContentCache` 新增 `evict(path)` / `evictAll(paths)`
- `WebRegistry` 新增 `setContentCache(...)`：登记表变更（覆盖注册 / 按插件或 tag 卸载）时主动失效受影响路径的缓存（含 pinned 常驻条目与 LRU 条目）
- `HttpOverMcPluginProxy` 启动时 `webRegistry.setContentCache(webContentCache)`
- `WebFrontendHandler`：**内存直存内容**（`registerPage(byte[])`）不再经缓存，直接 `resolveBytes()`；磁盘文件 / jar 资源仍走缓存（保留 lastModified 热替换判定）

**(2) 同端口嗅探卡死修复 + 上游转播覆盖扩展**

- `AbstractNettyHttpSniffer`（+326 行）、`StandaloneHttpServer`（+191 行）、`HttpSnifferDeps`（新增 `upstreamRegistry` 字段）修复同端口嗅探卡死
- `HttpOverMcPluginProxy`：版本兼容嗅探器 / Standalone 服务器注入 `UpstreamRegistry`，上游 HTTP/WebSocket 转播覆盖到 adapter 嗅探器
- `HttpOverMcPluginProxy` 关停时 `WsTunnel.shutdown()`

**(3) WebSocket 升级透传重构**

- 新增 `WsTunnel`（493 行）、`WsTunnelMeta`、`WsClientBridge`；`UpgradeContext` 重构（`getMeta()`）；`WssRelayTunnel` 大幅精简改走 `WsTunnel`；`AbstractNettyHttpSniffer.MODE_WS`

**(4) 扩展声明页（DeclaredPage：SPA 路由等非物理文件页面）— 本次需同步的 API**

- `WebRegistry.DeclaredPage` 独立表（`declaredPages`）：**不进入 `listEntries()`**，不参与内容伺服 / 缓存 / 权限判定，ERP 网页管理表格不读取它
- `WebRegistry`：`declarePage(owner, route, desc[, tag])`、`listDeclaredPages([owner])`、`unregisterDeclaredPagesByTag(tag)`
- `WebPageApi` 新增 6 个方法（`declarePage` ×3、`listDeclaredPages` ×2、`unregisterDeclaredPagesByTag`）
- `SoysExpansion` 新增：
  - `protected void registerDeclaredPages()`（默认空操作；`registerPages()` 在目录托管与 `setSpaFallback` 之后调用，**无论 `resourceRoot()` 是否为空都会调用**）
  - `protected final WebRegistry.DeclaredPage declarePage(String route, String description)`（owner 取 `getOwner()`，tag 自动带 `expansion:<identifier>`；`unregisterPages()` 经 `unregisterByTag(tag)` 统一卸载）
- 路径规则：自动补前导 `/`；不以 `/web/plugins/` 开头时补 `/web/plugins/<owner>` 前缀；已带 `/web/plugins/` 前缀必须落在本 owner 命名空间内；拒绝 `http(s)://`、`//`；同 owner 同 path 幂等覆盖；被其它 owner 的声明页或物理登记项占用 → 返回 `null` 并 warn
- `PagesSubCommand`：`/soyshttp pages` 无参**仅列声明页**；`all` 末尾追加「扩展声明页」分区；每行 `[声明页]` + owner + 说明
- `language/zh_cn.yml`、`en_us.yml` 各 +15 行文案

**(5) 其它**

- `SystemServiceImpl.getVersion()` → `1.5.2`；pom `<revision>` 1.5.2；docs 中英双语（第3章 3.2.3、第8章 8.5.1、附录 API 参考）
- `6a63d31`：核心自带首页 `dist/index.html` 三页重构（仅影响主插件自身首页，与本插件无关）

### 3. 公共 API 兼容性（javap 对比 1.5.0 测试服 jar vs 1.5.2 重编 jar）

- 共有顶层类 266 个，逐行比对 `javap -protected` 成员签名：**移除行 0**，新增行 24（全部为 DeclaredPage 系列方法、`WebContentCache.evict/evictAll`、`WebRegistry.setContentCache`、`StandaloneHttpServer` 构造器带 `UpstreamRegistry`、`HttpSnifferDeps` 新构造器、`UpgradeContext` 新构造器 / `getMeta()`、`MODE_WS`、`WsTunnelMeta.CLIENT_RELAY_NAME`）
- 类清单 377 → 388：新增 `StandaloneHttpServer$*`、`AbstractNettyHttpSniffer$*`、`HttpUpstreamProxy$BodyTooLargeException`、`UpstreamTls*`、`WsClientBridge`、`WsTunnel*`、`WsTunnelMeta`；移除 `WssRelayTunnel$1/$2/$Sink/$UpstreamHandler`（内部匿名类，无外部引用）
- **结论：1.5.0 编译的插件（MCERP 1.5.0、SOYSHTTPOverMC-ERP 1.5.0、其它 SOYS 插件）在 1.5.2 运行时上二进制兼容**

---

## 四、对本插件的逐项影响

### 1. Java 代码：实际引用签名全部一致

本插件引用的 core 类型：`SoysExpansion`、`SoysHttpOverMcApi`、`PlatformYaml`、`AjaxResult`、`ConfigUtil`、`JsonReader`、`ApiRequestContext` 以及注解 `ApiName / ApiPermission / ApiPublic / GetMapping / PathVariable / PostMapping / PutMapping / RequestBody / RequestMapping / RequestParam`；MCERP：`McerpExpansion`、`ErpMenus`。
以上签名 1.5.0 → 1.5.2 全部保持不变，除本次新增的两个 `registerDeclaredPages()` 覆写外零代码改动。

### 2. 扩展声明页（本次新增代码）

| 归属扩展 | `registerDeclaredPages()` 声明 | 最终 path（`/soyshttp pages` 展示） | 说明 |
|---|---|---|---|
| `OceanBoxExpansion`（tag `expansion:SOYSOceanBox`） | `declarePage("/index", "管理后台首页（ERP 欢迎页）")` | `/web/plugins/SOYSOceanBox/index` | 访问 `/web/plugins/SOYSOceanBox/` 经框架目录索引兜底跳到这里，命中 `dist/index.html` 后 vue-router 渲染欢迎页（`erp-vue` constantRoutes 的 `index` 路由） |
| `OceanBoxErpExpansion`（tag `expansion:SOYSOceanBox-ERP`） | `declarePage(pageDirRoot() + "/pools", "礼包列表（ERP 菜单）")` | `/web/plugins/SOYSOceanBox/soysoceanboxerp/pools` | 菜单「礼包列表」 |
| 同上 | `declarePage(pageDirRoot() + "/config-group/config", "核心配置（ERP 菜单）")` | `/web/plugins/SOYSOceanBox/soysoceanboxerp/config-group/config` | 菜单「插件配置 → 核心配置」 |
| 同上 | `declarePage(pageDirRoot() + "/logs", "日志查询（ERP 菜单）")` | `/web/plugins/SOYSOceanBox/soysoceanboxerp/logs` | 菜单「日志查询」 |

设计口径（对齐 SOYSMyLoot / CustomPanel 既有写法）：

- ERP 菜单页在 `OceanBoxErpExpansion` 内声明（该类 `resourceRoot()=null`，1.5.2 起 `registerPages()` 仍会调用 `registerDeclaredPages()`）；路径以 `pageDirRoot()`（`/web/plugins/SOYSOceanBox/soysoceanboxerp`）为基准，与前端 `soysContext.moduleRoot` 及菜单 component 同源，不手写模块目录段
- 模块根 `/soysoceanboxerp`（重定向到 `/pools`）与目录节点 `/config-group`（`NestedRouterView` 纯容器）不单独声明
- 玩家侧页面 `dist/player/index.html` 是**物理文件**，已随 `dist` 目录登记为物理条目（`/soyshttp pages all` 可见），不再重复声明
- 声明页只用于 `/soyshttp pages` 展示，不改变实际访问：管理端深链可打开仍依赖 `OceanBoxExpansion` 的 `dist` 托管与 `spaFallback=true`（history 模式回退 `index.html`）

离线校验（直接调用 1.5.2 `WebRegistry.declarePage` 模拟 `SoysExpansion.declarePage` 的 owner/tag 传参）：

```
DECLARED|/web/plugins/SOYSOceanBox/index|owner=SOYSOceanBox|tag=[expansion:SOYSOceanBox]
DECLARED|/web/plugins/SOYSOceanBox/soysoceanboxerp/config-group/config|owner=SOYSOceanBox|tag=[expansion:SOYSOceanBox-ERP]
DECLARED|/web/plugins/SOYSOceanBox/soysoceanboxerp/logs|owner=SOYSOceanBox|tag=[expansion:SOYSOceanBox-ERP]
DECLARED|/web/plugins/SOYSOceanBox/soysoceanboxerp/pools|owner=SOYSOceanBox|tag=[expansion:SOYSOceanBox-ERP]
COUNT=4
UNREGISTER_ERP=3 left=1
UNREGISTER_MAIN=1 left=0
```

字节码校验（`javap -c`）：`OceanBoxExpansion.registerDeclaredPages()` 调用 `declarePage("/index", …)`；`OceanBoxErpExpansion.registerDeclaredPages()` 调用 `pageDirRoot()` 后拼 `/pools`、`/config-group/config`、`/logs` 三次 `declarePage`。

### 3. 缓存失效修复：正向收益，无需适配

本插件页面是 `dist` 物理文件登记（磁盘优先惰性，磁盘不存在回退 jar 资源），走 `WebContentCache`；本插件不在运行期调用 `registerPage(byte[])` 动态改内容。
1.5.2 后：扩展 reload / 按 tag 卸载时缓存同步失效，不再出现「重新登记后仍拿到旧字节」的窗口；内存直存内容绕过缓存不影响本插件（本插件不适用该路径）。

### 4. 同端口嗅探卡死 / WS 升级透传 / 上游转播 TLS：不涉及

本插件未注册 upstream 路由、未使用 WebSocket / WSS 隧道、未使用 `HttpUpstreamProxy`。1.5.1 的 TLS 校验加固与 1.5.2 的嗅探器 / WS 透传改动均不触及本插件调用面；若测试服使用同端口嗅探模式，属框架层净收益。

### 5. 前端：无需重建

- 管理端 SPA（`erp-vue`）：`mode = spaFallback ? 'history' : 'hash'`、`base = pageBase`、`moduleRoot = /soysoceanboxerp`，契约字段（`scheme / host / port / apiPrefix / pluginsPrefix / apiFullPrefix / pageFullPrefix / webResourcePrefix / spaFallback / pageBase` 等）在 1.5.2 无变化，`dist/` 产物无需重新构建
- 玩家端 `dist/player/`：静态文件 + 相对 API 回退逻辑，不受影响
- 语义提示：`/soyshttp pages` 默认视图从「全部登记项」改为「仅声明页」（1.5.2 行为变更）；管理员若要看全部登记项（含物理 dist 资源）需执行 `/soyshttp pages all`

### 6. 构建与运行时联动（关键）

- `SOYSHTTPOverMC` 是 system scope 依赖，**不打入本插件 jar**；运行时由服务器插件提供
- 新 `SOYSOceanBox-1.0.0.jar` 编译进了对 1.5.2 新方法 `SoysExpansion.declarePage(String,String)` 的调用 → 测试服必须运行 1.5.2 核心；若仍在 1.5.0 上运行会抛 `NoSuchMethodError: SoysExpansion.declarePage`
- 实测测试服 `plugins\SOYSHTTPOverMC-1_12-1.5.2.jar`（5,921,456 B）已就位，且 10:24:34 启动日志确认 `Loading SOYSHTTPOverMC v1.5.2`；与重编产物逐条目 CRC 一致
- 其它插件无需随动：全量 javap 比对确认无 API 移除

---

## 五、构建与部署记录

### 构建

```
mvn -B -f pom.xml -DskipTests clean package
→ BUILD SUCCESS，Total time 14.460 s（2026-12-18 10:47:43，终态：soys.version=1.5.2 + mcerp.version=1.5.2）
```

产物校验（终态包）：

| 项 | 值 |
|---|---|
| 路径 | `target\SOYSOceanBox-1.0.0.jar` |
| 字节数 | 5,498,419 |
| SHA256 | `62E8557D4CC7742D713B0366C2B40505C4334BB4FC47D03C1DF40C648503A57E` |
| zip 条目 | 250（dist 静态资源 100） |
| 框架类混入 | 0（`com/github/cocosoys/mc/soyshttpovermc/*` 与 `mcerp/*` 均为 0 条） |
| 相对上一版 | 5,497,989 B → 5,498,419 B（+430 B；其中仅升 core 1.5.2 的中间包为 5,498,473 B，随后同步 mcerp 1.5.2 重建为 5,498,419 B，-54 B 系 MCERP 1.5.2 类常量池差异） |

### 部署（测试服 `D:\MyGame\Minecraft\Server\Spigot\1.12.2\plugins`）

| 项 | 值 |
|---|---|
| 旧包备份 | `.workbuddy\backup\20261218-1025-deploy\SOYSOceanBox-1.0.0.jar`（5,497,989 B，SHA256 `FBA9957237171684C5F82102EC1CD1F96F744D0C89005340254FAC06D6E4A325`） |
| 目标 | `plugins\SOYSOceanBox-1.0.0.jar` |
| 部署结果 | ✅ 已覆盖：5,498,419 B，SHA256 `62E8557D4CC7742D713B0366C2B40505C4334BB4FC47D03C1DF40C648503A57E`，与 `target` 产物一致 |

部署过程：10:25–10:33 首轮因服务器运行（Spigot PID 33564，10:24:27 启动）jar 被 JVM 句柄锁定而未能覆盖，新包曾暂存为 `SOYSOceanBox-1.0.0.jar.pending`；10:47:58 检测到测试服已停服（25565 未监听、jar 解锁），在停服窗口完成替换并校验 SHA256（`.pending` / `.new` 临时文件已清理）。

**实机启动验证**（2026-12-18 10:48:54 测试服重启后的 `latest.log`）：

- `Loading SOYSHTTPOverMC v1.5.2`、`Loading MCERP v1.5.2`、`Loading SOYSOceanBox v1.0.0`
- `[SOYSOceanBox] Enabling SOYSOceanBox v1.0.0` 正常；随后 4 条 `声明扩展页` 全部登记：`/web/plugins/SOYSOceanBox/index`、`/web/plugins/SOYSOceanBox/soysoceanboxerp/pools`、`…/config-group/config`、`…/logs`
- `SoysExpansion 已注册: SOYSOceanBox (owner=SOYSOceanBox, pages=87, cors=true)`；无 `NoSuchMethodError` / `NoClassDefFoundError`，MCERP / SOYS / SOYSOceanBox 相关无 ERROR

---

## 六、手动测试建议项

1. 启动服务端，确认日志出现 `Loading SOYSHTTPOverMC v1.5.2`、`Loading MCERP v1.5.2`、`Enabling SOYSOceanBox v1.0.0`，无 `NoSuchMethodError` / `NoClassDefFoundError`
2. 控制台执行 `/soyshttp pages`：应列出 4 条 SOYSOceanBox 声明页（同时还会列出 MCERP 1.5.2 的宿主声明页与其它已适配插件的声明页，见 `MCERP-1.5.2-升级影响分析.md`）：
   - `/web/plugins/SOYSOceanBox/index` —— 管理后台首页（ERP 欢迎页）
   - `/web/plugins/SOYSOceanBox/soysoceanboxerp/pools` —— 礼包列表（ERP 菜单）
   - `/web/plugins/SOYSOceanBox/soysoceanboxerp/config-group/config` —— 核心配置（ERP 菜单）
   - `/web/plugins/SOYSOceanBox/soysoceanboxerp/logs` —— 日志查询（ERP 菜单）
   启动日志中也应有 4 条 `声明扩展页: … (owner=SOYSOceanBox)` 记录
3. `/soyshttp pages all`：末尾「扩展声明页」分区应出现以上 4 条；物理条目 `/web/plugins/SOYSOceanBox/player/index.html` 等仍在主列表
4. 浏览器直接访问 `/web/plugins/SOYSOceanBox/`（应落到欢迎页 `/index`）与 `/web/plugins/SOYSOceanBox/soysoceanboxerp/pools`，深链刷新正常（SPA 回退）
5. ERP 控制台「海洋宝箱」三个菜单（礼包列表 / 插件配置 → 核心配置 / 日志查询）可正常进入与操作
6. 玩家端 `/web/plugins/SOYSOceanBox/player/index.html` 打开正常、抽奖 / 领取接口正常