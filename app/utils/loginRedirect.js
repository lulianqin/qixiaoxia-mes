// 登录跳转辅助：保留当前页面作为 redirect，登录后回到扫码/业务目标页

/**
 * 当前页面应用内路由（含 query）。
 * H5 从地址栏 hash 取；APP/小程序从页面栈取。
 */
export function currentRoute() {
  // #ifdef H5
  const hash = window.location.hash || ''
  return hash.startsWith('#/') ? hash.substring(1) : ''
  // #endif
  // #ifndef H5
  const pages = getCurrentPages()
  const cur = pages[pages.length - 1]
  if (!cur) return ''
  const opts = cur.options || {}
  const qs = Object.keys(opts).map(k => k + '=' + opts[k]).join('&')
  return '/' + cur.route + (qs ? '?' + qs : '')
  // #endif
}

/** 登录页地址：非登录页时带 redirect，登录成功后回跳原页面 */
export function buildLoginUrl() {
  const route = currentRoute()
  const needRedirect = route && route !== '/' && !route.startsWith('/pages/login')
  return '/pages/login' + (needRedirect ? '?redirect=' + encodeURIComponent(route) : '')
}
