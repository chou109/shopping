<template>
  <main class="auth-page" data-role="admin">
    <div class="auth-shell">
      <aside class="auth-story" aria-hidden="true">
        <strong>平台运营中心</strong>
        <p>管理商家、商品类目与平台服务。</p>
        <div class="auth-illustration"></div>
      </aside>
      <el-form ref="loginRef" :model="loginForm" :rules="loginRules" class="auth-card">
        <span class="auth-brand">ESHOP</span>
        <h1 class="auth-title">平台管理登录</h1>
        <el-form-item prop="username">
          <el-input v-model="loginForm.username" type="text" size="large" autocomplete="username" label="账号" aria-label="账号" placeholder="账号">
            <template #prefix><svg-icon icon-class="user" class="el-input__icon input-icon" /></template>
          </el-input>
        </el-form-item>
        <el-form-item prop="password">
          <el-input v-model="loginForm.password" type="password" show-password size="large" autocomplete="current-password" label="密码" aria-label="密码" placeholder="密码"
            @keyup.enter="handleLogin">
            <template #prefix><svg-icon icon-class="password" class="el-input__icon input-icon" /></template>
          </el-input>
        </el-form-item>
        <el-form-item prop="code" v-if="captchaEnabled">
          <div class="auth-captcha">
            <el-input v-model="loginForm.code" size="large" auto-complete="off" label="验证码" aria-label="验证码" placeholder="验证码"
            @keyup.enter="handleLogin">
            <template #prefix><svg-icon icon-class="validCode" class="el-input__icon input-icon" /></template>
          </el-input>
            <button type="button" class="captcha-refresh" aria-label="刷新验证码" @click="getCode">
              <img v-if="codeUrl" :src="codeUrl" alt="验证码" />
              <span v-else>重新加载</span>
            </button>
          </div>
        </el-form-item>
        <el-checkbox v-model="loginForm.rememberMe">记住账号</el-checkbox>
        <el-form-item>
          <el-button :loading="loading" size="large" type="primary" class="auth-submit" @click.prevent="handleLogin">
            <span v-if="!loading">登录</span>
            <span v-else>登录中…</span>
          </el-button>
          <div class="auth-switch" v-if="register">
            <router-link :to="'/register'">立即注册</router-link>
          </div>
        </el-form-item>
      </el-form>
    </div>
  </main>
</template>

<script setup>
import { getCodeImg } from "@/api/login";
import Cookies from "js-cookie";
import useUserStore from '@/store/modules/user'

const userStore = useUserStore()
const router = useRouter();
const { proxy } = getCurrentInstance();

const loginForm = ref({
  username: "",
  password: "",
  rememberMe: false,
  code: "",
  uuid: ""
});

const loginRules = {
  username: [{ required: true, trigger: "blur", message: "请输入您的账号" }],
  password: [{ required: true, trigger: "blur", message: "请输入您的密码" }],
  code: [{
    trigger: "change",
    validator: (_rule, value, callback) => {
      if (captchaEnabled.value && !value) callback(new Error("请输入验证码"));
      else callback();
    }
  }]
};

const codeUrl = ref("");
const loading = ref(false);
// 验证码开关
const captchaEnabled = ref(true);
// 注册开关
const register = ref(false);

function handleLogin() {
  proxy.$refs.loginRef.validate(valid => {
    if (valid) {
      loading.value = true;
      // 只记住账号名，不在浏览器中保存密码。
      Cookies.remove("password");
      if (loginForm.value.rememberMe) {
        Cookies.set("username", loginForm.value.username, { expires: 30 });
        Cookies.set("rememberMe", "true", { expires: 30 });
      } else {
        // 否则移除
        Cookies.remove("username");
        Cookies.remove("rememberMe");
      }
      // 调用action的登录方法
      userStore.login(loginForm.value).then(() => {
        const redirect = router.currentRoute.value.query.redirect
        const destination = typeof redirect === 'string' && /^\/(?![\/\\])/.test(redirect)
          ? router.resolve(redirect) : null
        router.replace(destination && !['/login', '/register'].includes(destination.path) ? destination.fullPath : '/')
      }).catch(() => {
        loading.value = false;
        // 重新获取验证码
        if (captchaEnabled.value) {
          getCode();
        }
      });
    }
  });
}

function getCode() {
  return getCodeImg().then(res => {
    captchaEnabled.value = res?.captchaEnabled === undefined ? true : Boolean(res.captchaEnabled);
    codeUrl.value = "";
    if (captchaEnabled.value) {
      if (!res.img || !res.uuid) throw new Error("验证码响应无效");
      codeUrl.value = "data:image/gif;base64," + res.img;
      loginForm.value.uuid = res.uuid;
    } else {
      loginForm.value.code = "";
      loginForm.value.uuid = "";
    }
  }).catch(() => {
    captchaEnabled.value = true;
    codeUrl.value = "";
    loginForm.value.code = "";
    loginForm.value.uuid = "";
    proxy.$modal.msgError("验证码加载失败，请点击验证码区域重试");
  });
}

function getCookie() {
  const username = Cookies.get("username");
  const rememberMe = Cookies.get("rememberMe");
  // 删除旧版本曾保存的可还原密码 Cookie；只保留账号名。
  Cookies.remove("password");
  loginForm.value = {
    username: username === undefined ? loginForm.value.username : username,
    password: "",
    rememberMe: rememberMe === "true"
  };
}

getCode();
getCookie();
</script>
