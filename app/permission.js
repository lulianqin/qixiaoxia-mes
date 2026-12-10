import { getToken } from '@/utils/auth'

// 登录页面
const loginPage = "/pages/login"
  
// 页面白名单
const whiteList = [
  '/pages/login', '/pages/register', '/pages/common/webview/index'
]

// 检查地址白名单
function checkWhite(url) {
  const path = url.split('?')[0]
  return whiteList.indexOf(path) !== -1
}

// 页面跳转验证拦截器
let list = ["navigateTo", "redirectTo", "reLaunch", "switchTab"]
list.forEach(item => {
  uni.addInterceptor(item, {
    invoke(to) {
      // 路由跳转前清除可能残留的全局 loading（uni.showLoading 跨页面不自动消失，
      // 若上个页面因异常未 hideLoading，loading 会盖到新页面，如"登录中"残留）
      uni.hideLoading()
      if (getToken()) {
        if (to.url === loginPage) {
          uni.reLaunch({ url: "/" })
        }
        return true
      } else {
        if (checkWhite(to.url)) {
          return true
        }
        // 保留当前访问目标（如扫码直达的报工页 URL），登录成功后回到该页
        let redirect = ''
        // #ifdef H5
        const hash = window.location.hash || ''
        redirect = hash.startsWith('#/') ? hash.substring(1) : ''
        // #endif
        const needRedirect = redirect && redirect !== '/' && !redirect.startsWith('/pages/login')
        uni.reLaunch({ url: loginPage + (needRedirect ? '?redirect=' + encodeURIComponent(redirect) : '') })
        return false
      }
    },
    fail(err) {
      console.log(err)
    }
  })
})
