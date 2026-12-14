# SOYS core 1.4.1 → 1.5.0 升级影响分析（SOYSOceanBox）

- 分析时间：2026-11-30
- 升级对象：SOYSHTTPOverMC core（1.4.1 → 1.5.0，2026-11 玩家身份模型升级）、MCERP（1.4.1 → 1.5.0，随动）
- 结论：**本插件代码零改动，仅需同步构建依赖版本；行为面为净收益，无破坏性影响**

---

## 一、结论摘要

| 维度 | 结论 |
|---|---|
| 编译依赖 | 必须同步（旧 MCERP-1.4.1.jar 已被 1.5.0 产物覆盖删除，不改 pom 直接编译失败） |
| Java 代码 | 无需改动（未引用 UUID 归一 / identity 相关 API） |
| 数据存储 | 无需改动（本插件档案主键是 Bukkit `Player#getUniqueId()`，与 core 的 identity_key 是两套独立体系） |
| 前端（管理端 / 玩家端） | 无需重建（`SoysContextContractVO` 契约字段 1.4.1 与 1.5.0 完全一致） |
| 权限 | 无变化（Bukkit 原生权限优先判定保留，plugin.yml 节点继续有效） |
| 服务器数据迁移 | 本服为 YAML 后端且权限表全空，无数据迁移动作 |

---

## 二、依赖机制的硬约束（必须改 pom 的真实原因）

本插件不是用 m2 坐标引用 SOYS 框架，而是 **system scope 指向同级工程的磁盘 jar**：

```xml
<!-- core -->
<systemPath>${project.basedir}/../SOYSHTTPOverMC/core/target/SOYSHTTPOverMC-1_12-${soys.version}.jar</systemPath>
<!-- MCERP（原硬编码 1.4.1） -->
<systemPath>${project.basedir}/../MCERP/target/MCERP-1.4.1.jar</systemPath>
```

`MCERP/target/MCERP-1.4.1.jar` 已在 2026-11-27 16:48 被 1.5.0 构建覆盖删除，target 目录只剩 `MCERP-1.5.0.jar`。
因此**不升级版本号 = systemPath 指向不存在的文件 = 插件无法编译**，这不是"顺手对齐版本"，而是阻断性依赖。

### 本次 pom 改动

```xml
<soys.version>1.5.0</soys.version>
+ <mcerp.version>1.5.0</mcerp.version>

<artifactId>MCERP</artifactId>
- <version>1.4.1</version>
+ <version>${mcerp.version}</version>
- <systemPath>${project.basedir}/../MCERP/target/MCERP-1.4.1.jar</systemPath>
+ <systemPath>${project.basedir}/../MCERP/target/MCERP-${mcerp.version}.jar</systemPath>
```

依赖 jar 实际存在性已核对：

| jar | 字节数 |
|---|---|
| `SOYSHTTPOverMC-1_12-1.5.0.jar` | 4,340,725 |
| `MCERP-1.5.0.jar` | 2,884,655 |

---

## 三、1.5.0 的真实变更内容

1.5.0 的核心增量是**玩家身份模型（identity）**，不是 API 表面扩张。

### 1. 身份键语义变更

- `soys_perm_user` 主键由 `uuid` 改为 `identity_key`
- `identity_key` 语义：1.7.10+ = 标准小写 UUID（36 位含 `-`）；1.6.4 = 玩家名（`[a-zA-Z0-9_]{1,16}`，不含 `-`）
- `uuid` 降级为普通列（1.6.4 恒 `null`）；`owner_id`、`soys_perm_user_group.uuid` 值域随之改变
- 新增 `PlayerNames.canonical()` 权威名归一，顺序为：在线玩家 → `ops.json` → AuthMe realName → 服务端 `players/*.dat` 纠正 → 回退输入（缓存 60s，reload 清空）

**修复的旧缺陷**：1.4.1 用 `UUID.nameUUIDFromBytes("OfflinePlayer:" + name)` 且名字不做小写处理，`admin` / `Admin` / `ADMIN` 会派生出 3 个不同 UUID，非 OP 玩家用不同大小写访问 `@ApiPermission` 端点即 403。1.5.0 起统一归一到权威名。

### 2. 登录令牌主体归一

`AuthLoginBridge.issueToken / issueByUsername0 / storeToken / recordWebLogin / recordGameLogin` 全部先过 `PlayerNames.canonical()`，
JWT `sub` 写入的是**权威名**（如 `Admin`）而非登录框输入原文（如 `admin`）。

### 3. 新增 upstream 路由表

`WebRegistry` 增加 `upstreamRegistry() / registerUpstream(prefix, target, tag, owner) / matchUpstream / unregisterUpstreamByTag`；
`WebFrontendHandler` 在本地路由前先匹配 upstream 并 `HttpUpstreamProxy.forward`，避免 `/api/*` 被 SPA 回退成 `index.html`。

### 4. config.yml 新增

```yaml
permission:
  identity:
    mode: auto          # auto | name | uuid
    name-key: lowercase # lowercase | exact
    legacy-warn: true
```

### 5. 类清单变化

374 → 378 个类，**无删除**，仅新增 4 个：`config/IdentityConfig`、`identity/IdentityKeys`、`identity/PlayerNames`、`identity/PlayerNames$Entry`。

---

## 四、对本插件的逐项影响

### 1. Java 代码：无影响

javap 逐类比对确认，本插件实际引用的 18 个 core 类型签名 **全部一致**：

`SoysHttpOverMcApi`、`SoysExpansion`（含 `$CorsSpec`）、`web.ApiRequestContext`、`util.AjaxResult`、`util.ConfigUtil`、`util.JsonReader`、`platform.PlatformYaml`，以及注解 `ApiName / ApiPermission / ApiPublic / Get / Post / Put / RequestMapping / RequestParam / RequestBody / PathVariable`。

本插件对 identity 体系**零引用**（无 `UuidUtil`、`IdentityKeys`、`PlayerNames`、`keyOf()`、`identity_key` 调用），两套身份体系互不干扰。

### 2. 玩家档案存储：无影响

全部存储实现（`YamlStorage / SqliteStorage / MysqlStorage / SqlStorage`）都以 **UUID** 为键：

- `MysqlStorage`：`uuid VARCHAR(36) NOT NULL, PRIMARY KEY (uuid)`
- `SqliteStorage`：`uuid TEXT NOT NULL PRIMARY KEY`
- `YamlStorage`：`config.getConfigurationSection("players." + player.getUuid())`

`name` 列只是冗余展示字段。1.5.0 的 identity_key 变化不触碰这套键空间。

### 3. Web 端点：正向收益

三个玩家端接口只用两类上下文能力：

```java
String name = ctx.getPlayerName();   // 判空 / 展示
Player online = ctx.getSyncPlayer(); // Bukkit.getPlayerExact(playerName) 主线程取实体
```

- 签名与语义 1.5.0 未变
- 因 1.5.0 把 `sub` 归一为权威名，`getPlayerExact` 的**大小写匹配失败风险被消除**（旧版输入 `admin` 而在线名 `Admin` 时会取不到实体 → 抽奖被拒）

### 4. 权限判定：无影响

`CombinedPermissionService` 1.5.0 的判定顺序仍是：

1. `super.hasPermission()` — Bukkit 原生权限（在线）+ 离线 OP 检查，命中直接放行
2. 遍历 `ProviderRegistry` 活跃提供者
3. 离线回落 `permission.offline-fallback`（本服为 `op-only`，改用 `PlayerNames.isOp` 做大小写不敏感判定）

`plugin.yml` 中 `soysoceanbox:erp:*` 全部节点的 `default: op` 语义保持有效，OP 管理员菜单不受影响。
1.5.0 只把 `Bukkit.getPlayerExact / getOfflinePlayer` 换成 `PlayerNames.online / isOp`，判定语义等价且更宽容。

### 5. ERP 菜单登记：无影响

`OceanBoxErpExpansion` 的 9 个 override（`displayName / icon / sortOrder / permission / wujie / pageRoot / menus / buildControllers / resourceRoot`）与 `McerpExpansion` 1.5.0 接口兼容，编译零报错。
菜单图标仍传内置名（`shopping / documentation / log`），MCERP 1.5.0 新增的"插件自带图片图标"是**可选增强**，字符串内置名用法未被移除（MCERP 自身菜单同样使用内置名）。

### 6. 前端契约：无影响

`SoysContextContractVO` 在 1.4.1 与 1.5.0 的字段集合完全一致：

`scheme / host / port / apiPrefix / pluginsPrefix / apiFullPrefix / pageFullPrefix / webResourcePrefix / spaFallback / pageBase / fpEnabled / fpStrict / erpModuleId / erpModuleRoot`

`dist/__SOYS_CONTEXT__.js` 是运行时占位注入，字段集不变 → 管理端与玩家端产物**无需重建**。

### 7. upstream 路由：不涉及

本插件未调用 `registerUpstream / matchUpstream / HttpUpstreamProxy`，不会被 1.5.0 新增的 upstream 优先匹配逻辑影响（该机制服务对象是 WebGame 一类跨模块代理）。

---

## 五、服务器侧状态与数据动作

| 项 | 实测状态 | 需要动作 |
|---|---|---|
| 存储后端 | `storage.backends.mysql.enabled: false` → **YAML 后端** | 文档中 SQL `DROP TABLE soys_perm_user / DELETE ...` **不适用** |
| 权限表内容 | `soys_perm_user.yml` / `soys_perm_permission.yml` / `soys_perm_user_group.yml` / `soys_perm_group.yml` 均为 `{}` 空表 | **无需迁移**（无数据可丢） |
| schema 元数据 | `soys_schema_meta.yml` 各表 `state: INSTALLED`，`update_time: 2026-11-30 11:06` | 1.5.0 已完成初始化，无需重跑 |
| `permission.identity` | `mode: auto`、`name-key: lowercase`、`legacy-warn: true`（1.12.2 → UUID 语义） | 保持默认即可 |

> 可选清理（非必需）：`soys_perm_user.yml` 的文件头仍是 1.4.1 模板注释（"记录键: 玩家 UUID"）。
> 表内无数据，删掉这 4 个空文件可让 1.5.0 在下次启动时用新模板重建，纯注释层面的整洁性动作，不影响功能。

硬依赖核对（文件名带中文前缀，Bukkit 按 plugin.yml 的 `name` 识别，不受影响）：

- `[金币]Vault.jar`、`[经济插件]PlayerPoints.jar`、`[变量]PlaceholderAPI.jar` 均在位
- `SOYSHTTPOverMC-1_12-1.5.0.jar`、`MCERP-1.5.0.jar`、`SOYSHTTPOverMC-ERP-1.5.0.jar` 均在位

---

## 六、构建与部署记录

### 构建

```
mvn -f pom.xml -DskipTests clean package
→ BUILD SUCCESS，Total time 16.069 s
```

产物校验：

| 项 | 值 |
|---|---|
| 路径 | `target\SOYSOceanBox-1.0.0.jar` |
| 字节数 | 5,490,665 |
| SHA256 | `CFA8264E25DFA9A06B9CFCC4B2B2DD1CB142F571D72895461BB869E87FE0F3BB` |
| zip 条目 | 249 |
| 框架类混入 | 0（`com/github/cocosoys/mc/soyshttpovermc/*` 与 `mcerp/*` 均为 0 条，system 依赖未被打入） |
| 前端资源 | `dist/index.html` 9,703、`dist/player/*` 全套（index.html 39,691 / index.js 38,324 / app.js 22,350 + `.gz` + assets） |

> 与上一版（5,490,585 B）相差 80 字节，来源是依赖 jar 版本变化后常量池/行号表差异，非功能变更。

### 部署

| 项 | 值 |
|---|---|
| 目标 | `D:\MyGame\Minecraft\Server\Spigot\1.12.2\plugins\SOYSOceanBox-1.0.0.jar` |
| 结果 | 覆盖成功，落盘 5,490,665 B，SHA256 与构建产物一致 |
| 旧包备份 | `.workbuddy\backup\20261130-1140-deploy\SOYSOceanBox-1.0.0.jar`（5,490,585 B，SHA `95A2B45D…`，即 1.4.1 编译版） |

> 服务器当前运行实例（Spigot PID 14272，2026-11-30 11:06 启动）已缓存旧 jar，**磁盘替换不影响运行中的进程，重启后加载新包**。

---

## 七、手动测试建议项

1. 重启服务端，确认控制台无 `UnknownDependency`、无 `NoSuchMethodError / NoClassDefFoundError`
2. `/soceanbox` 玩家端页面打开，抽奖 / 领取全链路正常，货币与次数显示正确
3. 管理端「海洋宝箱」菜单入口可见，礼包列表 / 核心配置 / 日志查询三页可进入
4. 任意大小写形式登录管理端（如 `admin` / `Admin`），菜单与接口均不再 403
5. 控制台搜索 `SOYSHTTPOverMC` 启动日志，确认 `permission.identity` 生效、无 identity 迁移告警
