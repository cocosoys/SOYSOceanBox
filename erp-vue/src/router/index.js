import Vue from 'vue'
import Router from 'vue-router'
import soysContext from '@/soys/context'

Vue.use(Router)

/* Layout：wujie 嵌入时主应用 MCERP 提供侧边栏（空 Layout）；直接访问时用完整 Layout（自带侧边栏） */
import RealLayout from '@/layout'
import EmptyLayout from '@/layout/Empty'
import NestedRouterView from '@/layout/NestedRouterView'

// wujie 子应用标记（主应用加载时注入 window.__POWERED_BY_WUJIE__）
export const isWujie = typeof window !== 'undefined' && !!window.__POWERED_BY_WUJIE__
const Layout = isWujie ? EmptyLayout : RealLayout

// 模块路由根：由 soys/context.js 的 ERP_IDENTIFIER（SOYSOceanBox-ERP）按 NameSafe.path
// 规则派生为 /soysoceanboxerp，与 MCERP MenuRouteServiceImpl 合成的模块路由 path 一致。
// 视图文件的物理目录名（@/views/soysoceanbox/**）属构建期资源路径，与此 URL 根互不影响。
const moduleRoot = soysContext.moduleRoot

/**
 * 公共路由：所有模式都加载（基础页面 + 兜底入口）。
 * 业务菜单的「展示数据」由后端 MCERP /auth/getRouters 下发，见 store/modules/permission.js；
 * 这里的业务页只负责「path → 组件」绑定，且必须挂在 moduleRoot 下，与后端模块路由同源。
 */
export const constantRoutes = [
  {
    path: '/redirect',
    component: Layout,
    hidden: true,
    children: [
      {
        path: '/redirect/:path(.*)',
        component: () => import('@/views/redirect')
      }
    ]
  },
  {
    path: '/login',
    component: () => import('@/views/login'),
    hidden: true
  },
  {
    path: '/register',
    component: () => import('@/views/register'),
    hidden: true
  },
  {
    path: '/404',
    component: () => import('@/views/error/404'),
    hidden: true
  },
  {
    path: '/401',
    component: () => import('@/views/error/401'),
    hidden: true
  },
  {
    path: '',
    component: Layout,
    redirect: 'index',
    children: [
      {
        path: 'index',
        component: () => import('@/views/index'),
        name: 'Index',
        meta: { title: '首页', icon: 'dashboard', affix: true }
      }
    ]
  },
  {
    path: '/lock',
    component: () => import('@/views/lock'),
    hidden: true,
    meta: { title: '锁定屏幕' }
  }
]

/**
 * 前端唯一需要维护的绑定：完整路由 path → Vue 组件。
 *
 * moduleRoutes 只是「纯 path → component 表」——不含 title / icon / alwaysShow / children
 * 等任何展示元数据。菜单的层级、标题、图标、顺序、可见性、权限全部以后端
 * MCERP MenuRouteServiceImpl 合成的 RouterVO 树为准
 * （GET /auth/getRouters → 客户端按 path === moduleRoot 裁剪）。
 *
 * 键必须是「完整递归 path」而非相对段：目录与其下同名叶子会撞键。
 * 目录节点统一用 NestedRouterView（纯 <router-view/>）——复用 RealLayout 会叠多层侧边栏，
 * 复用 Empty.vue 会叠多层 100vh 外壳。「插件配置」目录下含一个三级叶子，
 * 目录节点（/config-group）本身用 NestedRouterView 做纯 router-view 容器。
 *
 * v7 起「抽奖规则」（/config-group/settings）已移除：冷却/消耗/条件/限额/保底/广播
 * 全部下沉到每个奖池，由「礼包列表」页的「抽奖规则」对话框逐池维护。
 *
 * name 只用于 vue-router 的路由身份（TagsView / keep-alive 缓存键），与菜单展示无关。
 */
const routeBindings = {
  [moduleRoot]: { component: Layout, name: 'OceanBoxRoot' },
  [moduleRoot + '/pools']: { component: () => import('@/views/soysoceanbox/pools/index'), name: 'Pools' },
  // M 目录节点同样必须有绑定：menuAdapter.buildMenuTree 会对每个节点查表，缺绑定即抛错
  [moduleRoot + '/config-group']: { component: NestedRouterView, name: 'ConfigGroup' },
  [moduleRoot + '/config-group/config']: { component: () => import('@/views/soysoceanbox/config/index'), name: 'Config' },
  [moduleRoot + '/logs']: { component: () => import('@/views/soysoceanbox/logs/index'), name: 'Logs' }
}

/** 对外暴露的纯 path → component 表（供 router/menuAdapter.js 查表）。 */
export const moduleRoutes = Object.keys(routeBindings).reduce((table, fullPath) => {
  table[fullPath] = routeBindings[fullPath].component
  return table
}, {})

/**
 * 由绑定表生成 vue-router 静态路由树（方案 X：保留静态注册）。
 * 层级由 path 前缀自动推导，不再手写 children 嵌套——
 * 「层级或图标忘了对齐后端」这类回归面被彻底移除。
 * 树里不含 meta.title / meta.icon / alwaysShow：这些是展示元数据，全部来自后端。
 */
function buildStaticRoutes(bindings) {
  const allPaths = Object.keys(bindings)
  if (!bindings[moduleRoot]) {
    throw new Error('[SOYS] 组件绑定表缺少模块根：' + moduleRoot)
  }
  const build = (fullPath) => {
    const binding = bindings[fullPath]
    const node = {
      path: fullPath === moduleRoot ? moduleRoot : fullPath.substring(fullPath.lastIndexOf('/') + 1),
      component: binding.component,
      name: binding.name
    }
    // 根路径重定向到第一个业务页（vue-router 行为，不是菜单展示数据）
    if (fullPath === moduleRoot) {
      node.redirect = moduleRoot + '/pools'
    }
    // 直接子级：以 fullPath + '/' 开头、且剩余部分不再含 '/'
    const childPaths = allPaths.filter(p =>
      p.indexOf(fullPath + '/') === 0 && p.substring(fullPath.length + 1).indexOf('/') === -1
    )
    if (childPaths.length) {
      node.children = childPaths.map(build)
    }
    return node
  }
  return [build(moduleRoot)]
}

/** 仅用于 vue-router 注册；不作为菜单数据源（菜单走后端 RouterVO 树）。 */
export const staticRoutes = buildStaticRoutes(routeBindings)

// 动态路由（预留）：菜单由后端 getRouters 驱动但静态注册，此处保持空
export const dynamicRoutes = []

// 防止连续点击多次路由报错
let routerPush = Router.prototype.push
let routerReplace = Router.prototype.replace
Router.prototype.push = function push(location) {
  return routerPush.call(this, location).catch(err => err)
}
Router.prototype.replace = function replace(location) {
  return routerReplace.call(this, location).catch(err => err)
}

export default new Router({
  // 契约声明插件级 SPA 回退（spaFallback=true，管理 SPA 位于 dist 根）才可用 history；
  // 否则 hash，避免深层 URL 刷新 404。base 取契约 pageBase（pageFullPrefix + "/"）。
  mode: soysContext.capabilities.spaFallback ? 'history' : 'hash',
  base: soysContext.pageBase,
  scrollBehavior: () => ({ y: 0 }),
  routes: constantRoutes.concat(staticRoutes)
})
