# MCERP 1.5.2 升级影响分析（SOYSOceanBox）

- 分析时间：2026-12-18
- 升级对象：MCERP 1.5.0 → 1.5.2（git `4f777e8..a0ac754`；提交 `a0ac754`，2026-12-18 10:38，本地与 `origin/master` 已一致）
- 结论：**`pom.xml` 的 `mcerp.version` 1.5.0 → 1.5.2 并重建；SOYSOceanBox 代码零改动；MCERP 公共 API 只增不减（0 移除）；MCERP 1.5.2 的扩展声明页只申报 MCERP 宿主自身页面（owner=MCERP），与 SOYSOceanBox 的 4 条声明页（owner=SOYSOceanBox）互不重叠；MCERP 1.5.2 运行期要求 SOYS core 1.5.2（测试服已具备）**

---

## 一、结论摘要

| 维度 | 结论 |
|---|---|
| MCERP 1.5.2 主题 | 适配 SOYS 1.5.2 的「扩展声明页 DeclaredPage」；`pom` 自身版本与 `soys.version` 同步 1.5.0 → 1.5.2 |
| 编译依赖 | SOYSOceanBox 的 `mcerp.version` 1.5.0 → 1.5.2（**必须**：`MCERP/target` 中 `MCERP-1.5.0.jar` 已被新一轮构建清除，不改直接构建失败）；`soys.version` 已是 1.5.2 |
| Java 代码 | **零改动**：仅 import `com.github.cocosoys.mc.mcerp.ErpMenus` 与 `com.github.cocosoys.mc.mcerp.McerpExpansion`，两者签名 1.5.2 未变 |
| 声明页 | 无冲突、无重复：MCERP 1.5.2 只声明宿主自身固定页（`/index`、`/login`、`/user/profile`）与 `erp_menu` 菜单页，全部在 `/web/plugins/MCERP/*` 命名空间、owner=MCERP；模块页按约定仍由模块插件（本插件）自行申报 |
| 数据存储 | 无变化（未改表结构、未新增配置键） |
| 前端（管理端 / 玩家端） | 无需重建 |
| 权限 | 无变化 |
| 服务器联动 | 测试服 `MCERP-1.5.0.jar` → `MCERP-1.5.2.jar`（旧包已备份）；MCERP 1.5.2 依赖 SOYS core 1.5.2（测试服已是 `SOYSHTTPOverMC-1_12-1.5.2.jar`）；其它以 MCERP 为依赖的工程不在本轮范围（见第四节第 5 条） |

---

## 二、MCERP 1.5.2 的 git 变更内容（`git show a0ac754`）

提交信息：`feat: 适配 SOYS 1.5.2 扩展声明页，升级 soys.version 至 1.5.2`

```
 pom.xml                                            |   4 +-
 .../cocosoys/mc/mcerp/ErpDeclaredPages.java        | 234 ++++++++++++++++++++
 .../java/com/github/cocosoys/mc/mcerp/MCERP.java   |  13 +
 .../cocosoys/mc/mcerp/McErpHostExpansion.java      | 123 ++++++++++++
 4 files changed, 372 insertions(+), 2 deletions(-)
```

### 1. `pom.xml`

- `<version>` 1.5.0 → 1.5.2
- `<soys.version>` 1.5.0 → 1.5.2

### 2. 新增 `ErpDeclaredPages`（+234 行，MCERP 可打开页面清单装配）

- `fixedPages()`：MCERP 前端 vue-router `constantRoutes` 中真实可打开的固定页 —— `/index` 运营总览（首页）、`/login` 登录页、`/user/profile` 个人中心（不含 `/401`、`/404`、`/redirect` 等错误页/中转路由）
- `menuPages()`：读取 `erp_menu` 表（内置 + 自定义 C 菜单），口径与 `MenuRouteServiceImpl.routeFromMenu` 一致：
  - 过滤：按钮 `F`、目录 `M`、隐藏 `visible=1`、外链 `isFrame=0`、`http(s)://` / `//` 站外地址、含 `:` / `*` / `?` / `#` 的参数化路由
  - 路径按父子链拼接（父链全路径 + 子级相对 path），规范化去重、`MAX_DEPTH=16` 防环
  - 说明 = 菜单名
- 纯计算、无状态：读取菜单表失败时退化为空清单，不阻断 MCERP 注册

### 3. `McErpHostExpansion` 扩展（+123 行）

- 常量 `DYNAMIC_PAGES_TAG = "mcerp:declared-pages"`：菜单表驱动菜单页的独立 tag，与宿主 dist 物理页 + 固定声明页 tag（`expansion:MCERP`）隔离
- `registerDeclaredPages()`（覆写 `SoysExpansion` 1.5.2 钩子）：先 `declarePage(route, desc)` 声明 3 条固定页（自动带 owner=MCERP、tag `expansion:MCERP`），再 `syncDeclaredPages()`
- `syncDeclaredPages()`（幂等增量）：
  - 取 `listDeclaredPages(owner=MCERP)` 中带 `mcerp:declared-pages` tag 的现存动态页
  - 目标集合 = `ErpDeclaredPages.menuPages()` 映射到 `fullPathOf(ownerName, route)`（`/web/plugins/MCERP/<route>`）
  - 若有旧路径已不在目标集合 → `unregisterDeclaredPagesByTag("mcerp:declared-pages")` 整组清空后重建（WebRegistry 无按 path 移除声明页接口）
  - 同 path 且说明未变 → 跳过；否则 `declarePage(owner, route, desc, DYNAMIC_PAGES_TAG)`
- `unregisterPages()`（覆写）：`super.unregisterPages()` 按 `expansion:MCERP` 清理物理页与固定声明页后，追加 `unregisterDeclaredPagesByTag("mcerp:declared-pages")`
- 明确边界（类注释）：“ERP 模块页（各模块 `McerpExpansion` 子类的页面）由各模块插件在自己的 `registerDeclaredPages()` 中申报（owner 为模块所属插件），不在本类范围内。”

### 4. `MCERP.java`（+13 行）

- 新增 `public void syncDeclaredPages()`：委托 `expansion.syncDeclaredPages()`，宿主扩展未注册时为空操作
- `mcerpReload()`（模块索引重建，由 `/mcerp reload`、`/soyshttp reload`（registerReloadHook）与启动后 20 tick 兜底扫描三处触发）末尾调用 `syncDeclaredPages()`：菜单表变化后同步声明页

---

## 三、公共 API 兼容性（javap：测试服 MCERP-1.5.0.jar vs MCERP-1.5.2.jar）

| 项 | 1.5.0 | 1.5.2 |
|---|---|---|
| jar 条目 | 327 | 329 |
| `com.github.cocosoys.mc.mcerp.*` 类数 | 70 | 72 |
| 新增类 | — | `ErpDeclaredPages`、`ErpDeclaredPages$Page` |
| 移除类 | — | 0 |
| 共有顶层类（68 个）公共/保护成员签名 | 移除 0 行 | 新增 4 行 |

新增 4 行签名：

- `public void MCERP.syncDeclaredPages()`
- `public static final String McErpHostExpansion.DYNAMIC_PAGES_TAG`
- `protected void McErpHostExpansion.registerDeclaredPages()`
- `protected void McErpHostExpansion.unregisterPages()`

**结论**：MCERP 1.5.0 编译的模块插件（`extends McerpExpansion`）在 MCERP 1.5.2 上二进制兼容；`McerpExpansion`、`ErpMenus` 及其余 66 个顶层类签名完全未变。

---

## 四、对 SOYSOceanBox 的逐项影响

### 1. `pom.xml`：`mcerp.version` 1.5.0 → 1.5.2（必须）

```xml
- <!-- SOYS 系框架版本：core(SOYSHTTPOverMC) 1.5.2（扩展声明页 DeclaredPage / 缓存失效 / 嗅探修复）；MCERP 保持 1.5.0（无非破坏性变更的上游构建） -->
+ <!-- SOYS 系框架版本：core(SOYSHTTPOverMC) 1.5.2 与 MCERP 1.5.2（均为扩展声明页 DeclaredPage 适配版本） -->
  <soys.version>1.5.2</soys.version>
- <mcerp.version>1.5.0</mcerp.version>
+ <mcerp.version>1.5.2</mcerp.version>
```

MCERP 1.5.2 构建后 `MCERP/target/` 只保留 `MCERP-1.5.2.jar` / `original-MCERP-1.5.2.jar`（`MCERP-1.5.0.jar` 已不存在），因此不改 `mcerp.version` 会在编译期直接报 system 依赖文件不存在。

| 依赖 | 路径 | 字节数 |
|---|---|---|
| SOYSHTTPOverMC core | `../SOYSHTTPOverMC/core/target/SOYSHTTPOverMC-1_12-1.5.2.jar` | 5,921,456 |
| MCERP | `../MCERP/target/MCERP-1.5.2.jar` | 2,891,867 |

### 2. Java 代码：零改动

- 本插件对 MCERP 的全部 import 只有 `com.github.cocosoys.mc.mcerp.ErpMenus` 与 `com.github.cocosoys.mc.mcerp.McerpExpansion`（均在 `OceanBoxErpExpansion.java`）
- `OceanBoxErpExpansion` 的 9 个 override（`displayName / icon / sortOrder / permission / wujie / pageRoot / menus / buildControllers / resourceRoot`）与 `McerpExpansion` 1.5.2 完全兼容
- 上一轮新增的 `OceanBoxErpExpansion.registerDeclaredPages()`（覆写自 `SoysExpansion` 的 1.5.2 钩子，非 MCERP API）无需改动

### 3. 扩展声明页：两套声明互不冲突、无重复

| 声明方 | owner | tag | 声明内容 |
|---|---|---|---|
| MCERP 1.5.2 `McErpHostExpansion` | `MCERP` | `expansion:MCERP`（固定页）/ `mcerp:declared-pages`（菜单页） | `/web/plugins/MCERP/index`、`/web/plugins/MCERP/login`、`/web/plugins/MCERP/user/profile` + `erp_menu` 菜单页（`/web/plugins/MCERP/<菜单路径>`） |
| SOYSOceanBox（本插件上一轮已实现） | `SOYSOceanBox` | `expansion:SOYSOceanBox` / `expansion:SOYSOceanBox-ERP` | `/web/plugins/SOYSOceanBox/index`、`/web/plugins/SOYSOceanBox/soysoceanboxerp/pools`、`…/config-group/config`、`…/logs` |

- owner 不同、命名空间不同（`/web/plugins/MCERP` vs `/web/plugins/SOYSOceanBox`），WebRegistry 的冲突检测（仅拦截「其它 owner 已占用的 path」）不会命中，也无重复条目
- MCERP 的类注释明确「ERP 模块页归模块插件申报」，与本插件 `OceanBoxErpExpansion.registerDeclaredPages()` 的分工一致（与 SOYSHTTPOverMC 1.5.2 文档示例「礼品阁」同一模式）
- `/soyshttp pages` 现在会同时看到 MCERP 的声明页与 SOYSOceanBox 的 4 条，各属其 owner

### 4. 运行期依赖

- MCERP 1.5.2 调用 SOYS 1.5.2 新 API（`declarePage / listDeclaredPages / unregisterDeclaredPagesByTag / WebRegistry.DeclaredPage`）→ 必须运行在 `SOYSHTTPOverMC 1.5.2` 上（1.5.0 会 `NoSuchMethodError`）。测试服已为 `SOYSHTTPOverMC-1_12-1.5.2.jar`（10:24:34 日志 `Loading SOYSHTTPOverMC v1.5.2`）✓
- SOYSOceanBox 未调用任何 MCERP 1.5.2 新 API（`MCERP.syncDeclaredPages`、`DYNAMIC_PAGES_TAG`），编译产物字节码仅引用 `McerpExpansion` / `ErpMenus` 的 1.5.0 已有签名 → 在 MCERP 1.5.0 或 1.5.2 上都能运行（无 `NoSuchMethodError` 风险）

### 5. 影响面（其它工程，不在本轮范围）

以下同级工程同样引用 MCERP 构建产物，本轮**未改动**，各自需按需同步 `mcerp.version`：

- `CustomPanel`、`SOYSMonthlyCard`、`SOYSPay`：pom 引用 `../MCERP/target/MCERP-${mcerp.version}.jar`（当前 `mcerp.version=1.5.0`，该文件已随 MCERP 1.5.2 构建清除）
- `SOYSGiftLoft`：直接写 `../MCERP/target/original-MCERP-1.5.0.jar`
- `WebGame`：`original-MCERP-1.0-SNAPSHOT.jar`
- `SOYSHTTPOverMC-ERP`：独立工程，未引用本 MCERP 构建产物

---

## 五、构建与部署记录

### 构建（SOYSOceanBox）

```
mvn -B -f pom.xml -DskipTests clean package
→ BUILD SUCCESS，Total time 14.460 s（2026-12-18 10:47:43）
```

| 项 | 值 |
|---|---|
| 路径 | `target\SOYSOceanBox-1.0.0.jar` |
| 字节数 | 5,498,419 |
| SHA256 | `62E8557D4CC7742D713B0366C2B40505C4334BB4FC47D03C1DF40C648503A57E` |
| zip 条目 | 250（dist 静态资源 100） |
| 框架类混入 | 0（`soyshttpovermc/*` 0 条、`mcerp/*` 0 条，system 依赖未打入） |
| 相对上一版 | 上一包（mcerp 1.5.0 时构建，5,498,473 B，SHA `0F58077A…`）→ 5,498,419 B（-54 B，MCERP 1.5.2 常量池差异） |

### 部署（测试服 `D:\MyGame\Minecraft\Server\Spigot\1.12.2\plugins`）

| 项 | 值 |
|---|---|
| MCERP 旧包备份 | `.workbuddy\backup\20261218-1048-mcerp-deploy\MCERP-1.5.0.jar`（2,885,013 B，SHA256 `5341343C3E55F7BCE86F87CDED9D68E037BA93AC415C1EE09EE85049F9A7E013`） |
| MCERP 新包 | `plugins\MCERP-1.5.2.jar`（2,891,867 B，SHA256 `DC4E3B59F6D0FF84AE9EA3DF067D1BD35616B7AFA30E704873F184BE592E5067`，与 `MCERP\target\MCERP-1.5.2.jar` 一致）；原 `MCERP-1.5.0.jar` 已移出 plugins 目录 |
| SOYSOceanBox 新包 | `plugins\SOYSOceanBox-1.0.0.jar`（5,498,419 B，SHA256 `62E8557D4CC7742D713B0366C2B40505C4334BB4FC47D03C1DF40C648503A57E`，与 `target` 产物一致）；旧 5,497,989 B 包已备份于 `.workbuddy\backup\20261218-1025-deploy\` |
| 部署时机 | 10:47:58 检测到测试服已停服（25565 未监听、两 jar 均可写），当即完成上述替换并逐个校验 SHA256；上一轮遗留的 `SOYSOceanBox-1.0.0.jar.pending` 在本次停服窗口一并完成替换与清理 |

> 注：`plugins` 目录还有其它会话遗留的 `MCERP-1.5.2.jar.new`（2,891,867 B）、`SOYSLinkTeam-1.0.0.jar.new` 文件，均为非 `.jar` 后缀，Bukkit 不会加载，本轮未擅动。

**实机启动验证**（2026-12-18 10:48:54 测试服重启后的 `latest.log`）：

- `Loading SOYSHTTPOverMC v1.5.2`、`Loading MCERP v1.5.2`、`Loading SOYSOceanBox v1.0.0`
- `[MCERP] Enabling MCERP v1.5.2` 正常；宿主声明扩展页共 10 条：固定页 `/web/plugins/MCERP/index`、`/login`、`/user/profile`，菜单页 `/web/plugins/MCERP/system/user`、`/system/menu`、`/system/dict`、`/system/config`、`/system/notice`、`/system/log/operlog`、`/system/log/logininfor`（全部 owner=MCERP，说明取菜单名）
- `SoysExpansion 已注册: MCERP (owner=MCERP, pages=129, cors=false)`；`[SOYSOceanBox] Enabling SOYSOceanBox v1.0.0` 正常并登记 4 条声明页；MCERP / SOYS / SOYSOceanBox 相关无 ERROR、无 `NoSuchMethodError` / `NoClassDefFoundError`
- 10:49:17 日志已见 `/web/plugins/MCERP/index.html` 常驻缓存加载与 TLS 握手，说明页面访问链路正常

---

## 六、手动测试建议项

1. 启动服务端：日志应出现 `Loading SOYSHTTPOverMC v1.5.2`、`Loading MCERP v1.5.2`、`Enabling SOYSOceanBox v1.0.0`，无 `NoSuchMethodError` / `NoClassDefFoundError`
2. 启动日志中 MCERP 应打印 3 条固定声明页（`/index`、`/login`、`/user/profile`，owner=MCERP）+ 按 `erp_menu` 表生成的菜单页声明（tag `mcerp:declared-pages`）；SOYSOceanBox 仍有 4 条声明页（`/web/plugins/SOYSOceanBox/index` 与 3 个 `/web/plugins/SOYSOceanBox/soysoceanboxerp/...`）
3. 控制台 `/soyshttp pages`：应同时列出 MCERP 与 SOYSOceanBox（及其它已适配插件）的声明页，路径前缀各自归属正确
4. 控制台 `/mcerp reload` 与 `/soyshttp reload` 后再次 `/soyshttp pages`：声明页数量不翻倍（幂等）；在 MCERP 后台增删/隐藏一个自定义 C 菜单后再 `/mcerp reload`，声明页随菜单表增减
5. MCERP 后台原有功能正常：登录、菜单、用户/角色/字典/配置/公告/日志、模块面板；ERP「海洋宝箱」三个菜单（礼包列表 / 插件配置 → 核心配置 / 日志查询）能进入、能操作
6. 玩家端 `/web/plugins/SOYSOceanBox/player/index.html` 打开正常、抽奖 / 领取接口正常