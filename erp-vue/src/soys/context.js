/**
 * SOYS 平台契约消费封装（@soys 契约 v5 · 严格消费）。
 *
 * 契约文件 public/__SOYS_CONTEXT__.js 由 MCERP / SOYS ContractInjector 按 owner 插件注入后下发，
 * 子应用只是接收方：这里【只读取】window.SOYS_CONTEXT 的既有字段，
 * 不新增任何全局命名、不改写契约文件、不提供任何兜底值。
 * 契约缺失或字段残缺一律视为部署错误并直接抛错，避免静默落到错误的 API / 页面命名空间。
 *
 * 契约原语（SoysContextContractVO，SOYS v1.4.1+）：
 *   scheme / host / port / apiPrefix / pluginsPrefix / apiFullPrefix / pageFullPrefix
 *   / webResourcePrefix / pageBase / spaFallback / fpEnabled / fpStrict
 *
 * v5：
 *   - apiBaseURL 直接取 apiFullPrefix（生产不再有 '/api' 兜底）；
 *   - pageBase 取契约 pageBase，history / hash 由契约 spaFallback 决定（管理 SPA 位于 dist 根，
 *     框架 SPA 回退指向插件根 index.html，生产可走 history）；
 *   - 显式声明 ERP_IDENTIFIER（与后端 ERP 扩展 getIdentifier() 一致），按 NameSafe.path 规则
 *     派生 moduleKey / moduleRoot，供路由根与页面内跳转使用，前端不再散落插件名字面量。
 *
 * 与模板示例（SOYSHTTPOverMC-ERP）的差异：本插件 owner 插件名是 SOYSOceanBox，而登记到 MCERP
 * 的 ERP 模块 identifier 是 SOYSOceanBox-ERP（约定后缀），MCERP MenuRouteServiceImpl 的模块
 * 路由 path 取 ERP identifier 的 NameSafe.path → /soysoceanboxerp，与 owner 名派生的
 * /soysoceanbox 不同名。契约并未暴露「ERP identifier」字段，故这里显式声明 ERP_IDENTIFIER。
 *
 * 唯一的例外：开发模式（npm run dev）没有托管层注入契约，此处按 .env.development 造一份
 * 最小契约（API 走 vue-cli 代理前缀、pageBase='/'、hash 路由），生产环境仍然严格抛错。
 */
const isDev = process.env.NODE_ENV === 'development'
const injected = typeof window !== 'undefined' ? window.SOYS_CONTEXT : null

let ctx = injected
if (!ctx) {
  if (!isDev) {
    throw new Error('[SOYS] 契约未注入：必须由托管层注入 __SOYS_CONTEXT__.js 后再加载本应用')
  }
  ctx = {
    scheme: 'http',
    host: 'localhost',
    port: 8080,
    apiPrefix: '/api',
    pluginsPrefix: '/plugins/SOYSOceanBox',
    apiFullPrefix: process.env.VUE_APP_BASE_API,
    pageFullPrefix: '/web/plugins/SOYSOceanBox',
    pageBase: '/',
    webResourcePrefix: '/web/plugins/SOYSOceanBox/page',
    spaFallback: false
  }
}

// 本应用运行所需的契约字段，缺一则视为契约版本不匹配 / 注入异常（不做静默兜底）
const REQUIRED_FIELDS = [
  'scheme', 'host', 'port', 'apiPrefix', 'pluginsPrefix', 'apiFullPrefix',
  'pageFullPrefix', 'pageBase', 'webResourcePrefix', 'spaFallback'
]
const missing = REQUIRED_FIELDS.filter(k => ctx[k] === undefined || ctx[k] === null || ctx[k] === '')
if (missing.length) {
  throw new Error('[SOYS] 契约字段缺失：' + missing.join(', '))
}

// owner 插件标识 = pluginsPrefix 的末段（/plugins/SOYSOceanBox → SOYSOceanBox）
const segments = ctx.pluginsPrefix.split('/').filter(Boolean)
const ownerPlugin = segments[segments.length - 1]

/**
 * ERP 模块 identifier：必须与后端 spring/erp/OceanBoxErpExpansion#getIdentifier() 一致。
 * 模板示例的 owner 名与 ERP identifier 同值，因此可直接由契约派生；本插件不同名，故显式声明。
 */
const ERP_IDENTIFIER = 'SOYSOceanBox-ERP'

// NameSafe.path：仅保留字母 / 数字 / 下划线并转小写
// （对齐 MCERP NameSafe.path() 与 MenuRouteServiceImpl.safeName() 的模块路由 path 规则）
const moduleKey = ERP_IDENTIFIER.replace(/[^A-Za-z0-9_]/g, '').toLowerCase()
if (!moduleKey) {
  throw new Error('[SOYS] ERP identifier 无法派生模块路由名：' + ERP_IDENTIFIER)
}
const moduleRoot = '/' + moduleKey

const apiBaseURL = ctx.apiFullPrefix
const pagePrefix = ctx.pageFullPrefix

const soysContext = {
  version: 5,
  server: ctx,                    // 服务器环境原语（只读）
  injected: !!injected,
  apiPrefix: ctx.apiPrefix,
  pluginsPrefix: ctx.pluginsPrefix,
  pagePrefix,                     // 契约 pageFullPrefix
  pageBase: ctx.pageBase,         // vue-router base（附属插件 = pageFullPrefix + "/"）
  apiBaseURL,                     // axios baseURL / 上传 action / 头像回显统一使用
  ownerPlugin,                    // owner 插件名（契约 pluginsPrefix 末段）
  erpIdentifier: ERP_IDENTIFIER,  // ERP 模块 identifier（与后端一致）
  moduleKey,                      // NameSafe.safe + toLowerCase
  moduleRoot,                     // 模块路由根（= MCERP MenuRouteServiceImpl 的 /<safeName>）
  loginUrl: '/login.html',
  capabilities: {
    spaFallback: ctx.spaFallback  // true → 可用 history；false → 必须 hash
  },

  /** 识别服务器提供的完整后端地址（基于注入原语运行时组装） */
  resolveServer() {
    const origin = ctx.scheme + '://' + ctx.host + (ctx.port && ctx.port !== 80 ? ':' + ctx.port : '')
    return {
      origin,
      scheme: ctx.scheme,
      host: ctx.host,
      port: ctx.port,
      backendBase: origin + apiBaseURL,
      loginUrl: origin + soysContext.loginUrl
    }
  }
}

// 暴露到全局便于浏览器控制台核对注入结果：window.SOYS_CONTEXT_API（既有调试通道，不新增命名）
if (typeof window !== 'undefined') {
  window.SOYS_CONTEXT_API = soysContext
}

export default soysContext
