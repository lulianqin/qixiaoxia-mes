<template>
  <view class="normal-login-container">
    <view class="logo-content align-center justify-center flex">
      <image style="width: 100rpx;height: 100rpx;" :src="globalConfig.appInfo.logo" mode="widthFix">
      </image>
      <text class="title">企小侠MES系统</text>
    </view>
    <view class="login-form-content">
      <view class="input-item flex align-center">
        <view class="iconfont icon-user icon"></view>
        <input v-model="loginForm.username" class="input" type="text" placeholder="请输入账号" maxlength="30" />
      </view>
      <view class="input-item flex align-center">
        <view class="iconfont icon-password icon"></view>
        <input v-model="loginForm.password" type="password" class="input" placeholder="请输入密码" maxlength="20" />
      </view>
      <view class="remember-row">
        <checkbox-group @change="onRememberChange">
          <label class="remember-label">
            <checkbox value="1" :checked="rememberMe" class="remember-check" />
            <text class="remember-text">记住密码</text>
          </label>
        </checkbox-group>
      </view>
      <view class="input-item flex align-center" style="width: 60%;margin: 0px;" v-if="captchaEnabled">
        <view class="iconfont icon-code icon"></view>
        <input v-model="loginForm.code" type="number" class="input" placeholder="请输入验证码" maxlength="4" />
        <view class="login-code"> 
          <image :src="codeUrl" @click="getCode" class="login-code-img"></image>
        </view>
      </view>
      <view class="action-btn">
        <button @click="handleLogin" :disabled="logging" class="login-btn cu-btn block bg-blue lg round">登录</button>
      </view>
      <view class="reg text-center" v-if="register">
        <text class="text-grey1">没有账号？</text>
        <text @click="handleUserRegister" class="text-blue">立即注册</text>
      </view>
      <view class="xieyi text-center">
        <text class="text-grey1">登录即代表同意</text>
        <text @click="handleUserAgrement" class="text-blue">《用户协议》</text>
        <text @click="handlePrivacy" class="text-blue">《隐私协议》</text>
      </view>
    </view>
     
  </view>
</template>

<script setup>
  import { ref, getCurrentInstance } from "vue"
  import { onLoad } from  "@dcloudio/uni-app"
  import { getToken } from '@/utils/auth'
  import { getCodeImg } from '@/api/login'
  import { useConfigStore, useUserStore } from '@/store'

  const { proxy } = getCurrentInstance()
  const globalConfig = useConfigStore().config
  const codeUrl = ref("")
  // 验证码开关：默认隐藏，后端 /captchaImage 返回开启时才展示，避免刷新瞬间闪现验证码框
  const captchaEnabled = ref(false)
  // 用户注册开关
  const register = ref(false)
  // 登录请求进行中标志：防止重复点击 + 保证 loading 只开关一次
  const logging = ref(false)
  // 记住密码（与 PC 端一致，勾选后本地保存账号密码，下次自动回填）
  const rememberMe = ref(false)
  const REMEMBER_KEY = "qxx:login:remember"
  // 登录后回跳目标（扫码直达页面时由路由守卫带入）
  let redirectUrl = ""
  const loginForm = ref({
    username: "",
    password: "",
    code: "",
    uuid: ""
  })

  /** 回填上次勾选「记住密码」时保存的账号密码 */
  function loadRemember() {
    try {
      const saved = uni.getStorageSync(REMEMBER_KEY)
      if (saved && saved.username) {
        loginForm.value.username = saved.username
        loginForm.value.password = saved.password || ""
        rememberMe.value = true
      }
    } catch (e) {
      // 本地缓存不可用时忽略，按空表单处理
    }
  }

  /** 勾选状态变化 */
  function onRememberChange(e) {
    rememberMe.value = !!(e.detail.value && e.detail.value.length)
  }

  /** 勾选则保存账号密码，未勾选则清空 */
  function saveRemember() {
    if (rememberMe.value) {
      uni.setStorageSync(REMEMBER_KEY, { username: loginForm.value.username, password: loginForm.value.password })
    } else {
      uni.removeStorageSync(REMEMBER_KEY)
    }
  }

  // 用户注册
  function handleUserRegister() {
    proxy.$tab.redirectTo(`/pages/register`)
  }

  // 隐私协议
  function handlePrivacy() {
    let site = globalConfig.appInfo.agreements[0]
    proxy.$tab.navigateTo(`/pages/common/webview/index?title=${site.title}&url=${site.url}`)
  }

  // 用户协议
  function handleUserAgrement() {
    let site = globalConfig.appInfo.agreements[1]
    proxy.$tab.navigateTo(`/pages/common/webview/index?title=${site.title}&url=${site.url}`)
  }

  // 获取图形验证码
  function getCode() {
    getCodeImg().then(res => {
      captchaEnabled.value = res.captchaEnabled === undefined ? true : res.captchaEnabled
        if (captchaEnabled.value) {
          codeUrl.value = 'data:image/gif;base64,' + res.img
          loginForm.value.uuid = res.uuid
        }
    })
  }

  // 登录方法
  async function handleLogin() {
    if (logging.value) return
    if (loginForm.value.username === "") {
      proxy.$modal.msgError("请输入账号")
    } else if (loginForm.value.password === "") {
      proxy.$modal.msgError("请输入密码")
    } else if (loginForm.value.code === "" && captchaEnabled.value) {
      proxy.$modal.msgError("请输入验证码")
    } else {
      saveRemember()
      logging.value = true
      // mask: true 阻止 loading 期间点击穿透导致重复登录
      uni.showLoading({ title: "登录中，请耐心等待...", mask: true })
      try {
        await useUserStore().login(loginForm.value)
        await loginSuccess()
      } catch (e) {
        // 失败必须关 loading：uni.showLoading 是全局模态、跨页面不消失，
        // 不关会让"登录中，请耐心等待..."永久残留，遮住后续所有 toast（如收货校验提示）。
        // request.js 已对网络/业务错误做了全局 toast，这里不再重复提示。
        if (captchaEnabled.value) {
          getCode()
        }
      } finally {
        uni.hideLoading()
        logging.value = false
      }
    }
  }

  // 登录成功后获取用户信息并跳转
  function loginSuccess() {
    return useUserStore().getInfo().then(() => {
      proxy.$tab.reLaunch(redirectUrl || '/pages/index')
    }).catch(() => {
      // getInfo 失败（网络异常等）不能让用户卡在登录页无反馈
      proxy.$modal.msgError('获取用户信息失败，请重试')
    })
  }

  // 解析 redirect 参数（兼容已解码/未解码两种形式）
  function resolveRedirect(options) {
    const raw = options && options.redirect
    if (!raw) return ""
    try {
      return decodeURIComponent(raw)
    } catch (e) {
      return raw
    }
  }

  onLoad((options) => {
    redirectUrl = resolveRedirect(options)
    //#ifdef H5
    if (getToken()) {
      proxy.$tab.reLaunch(redirectUrl || '/pages/index')
    }
    //#endif
  })

  getCode()
  loadRemember()
</script>

<style lang="scss" scoped>
  page {
    background-color: #ffffff;
  }

  .normal-login-container {
    width: 100%;

    .logo-content {
      width: 100%;
      font-size: 21px;
      text-align: center;
      padding-top: 15%;

      image {
        border-radius: 4px;
      }

      .title {
        margin-left: 10px;
      }
    }

    .login-form-content {
      text-align: center;
      margin: 20px auto;
      margin-top: 15%;
      width: 80%;

      .input-item {
        margin: 20px auto;
        background-color: #f5f6f7;
        height: 45px;
        border-radius: 20px;

        .icon {
          font-size: 38rpx;
          margin-left: 10px;
          color: #999;
        }

        .input {
          width: 100%;
          font-size: 14px;
          line-height: 20px;
          text-align: left;
          padding-left: 15px;
        }

      }

      .login-btn {
        margin-top: 40px;
        height: 45px;
      }

      .remember-row {
        display: flex;
        align-items: center;
        justify-content: flex-start;
        margin: -10px 0 0 10px;

        .remember-label {
          display: flex;
          align-items: center;
        }

        .remember-check {
          transform: scale(0.7);
        }

        .remember-text {
          font-size: 13px;
          color: #666;
        }
      }
      
      .reg {
        margin-top: 15px;
      }
      
      .xieyi {
        color: #333;
        margin-top: 20px;
      }
      
      .login-code {
        height: 38px;
        float: right;
      
        .login-code-img {
          height: 38px;
          position: absolute;
          margin-left: 10px;
          width: 200rpx;
        }
      }
    }
  }
</style>
