<template>
  <main class="auth-page">
    <el-form ref="loginForm" :model="loginForm" :rules="loginRules" class="auth-card">
      <RouterLink to="/index" class="auth-brand"><img src="@/assets/logo/logo.png" alt="" />ESHOP 商城</RouterLink>
      <h1 class="auth-title">登录商城</h1>
      <el-radio-group v-model="loginForm.clientType" class="login-role" aria-label="登录身份" :disabled="loading">
        <el-radio-button value="user">消费者</el-radio-button>
        <el-radio-button value="merchant">商家</el-radio-button>
      </el-radio-group>
      <el-form-item prop="username">
        <el-input v-model="loginForm.username" type="text" label="账号" aria-label="账号" autocomplete="username" placeholder="账号">
          <template #prefix>
            <el-icon class="el-input__icon">
              <UserFilled />
            </el-icon>
          </template>
        </el-input>
      </el-form-item>
      <el-form-item prop="password">
        <el-input v-model="loginForm.password" type="password" label="密码" aria-label="密码" autocomplete="current-password" placeholder="密码" @keyup.enter="handleLogin">
          <template #prefix>
            <el-icon class="el-input__icon">
              <Lock />
            </el-icon>
          </template>
        </el-input>
      </el-form-item>
      <el-form-item v-if="captchaEnabled" prop="code">
        <div class="auth-captcha">
          <el-input v-model="loginForm.code" auto-complete="off" label="验证码" aria-label="验证码" placeholder="验证码" @keyup.enter="handleLogin">
          <template #prefix>
            <el-icon class="el-input__icon">
              <ElementPlus />
            </el-icon>
          </template>
        </el-input>
          <button type="button" class="login-code-button" aria-label="刷新验证码" @click="getCode">
            <img v-if="codeUrl" :src="codeUrl" alt="验证码" />
            <span v-else>重新加载</span>
          </button>
        </div>
      </el-form-item>
      <el-checkbox v-model="loginForm.rememberMe">记住账号</el-checkbox>
      <el-button :loading="loading" type="primary" class="auth-submit" @click="handleLogin">登录</el-button>
      <p v-if="loginForm.clientType === 'user'" class="auth-switch">没有账号？<RouterLink to="/register">注册</RouterLink></p>
      <p v-else class="auth-switch">商家账号由平台创建并绑定店铺</p>
    </el-form>
  </main>
</template>

<script>
import { getCodeImg } from "@/api/login";
import Cookies from "js-cookie";

export default {
  name: "Login",
  data() {
    return {
      codeUrl: "",
      captchaEnabled: true,
      loginForm: {
        username: "",
        clientType: this.$route.query.role === 'merchant' ? 'merchant' : 'user',
        password: "",
        rememberMe: false,
        code: "",
        uuid: ""
      },
      loading: false
    };
  },
  computed: {
    loginRules() {
      return {
        username: [{ required: true, trigger: "blur", message: "用户名不能为空" }],
        password: [{ required: true, trigger: "blur", message: "密码不能为空" }],
        code: [{
          trigger: "change",
          validator: (_rule, value, callback) => {
            if (this.captchaEnabled && !value) callback(new Error("验证码不能为空"));
            else callback();
          }
        }]
      };
    }
  },
  created() {
    this.getCode();
    this.getCookie();
  },
  methods: {
    getCode() {
      return getCodeImg().then(res => {
        this.captchaEnabled = res?.captchaEnabled === undefined ? true : Boolean(res.captchaEnabled);
        this.codeUrl = '';
        if (this.captchaEnabled && (!res.img || !res.uuid)) {
          throw new Error('验证码响应无效');
        }
        if (this.captchaEnabled) {
          this.codeUrl = "data:image/gif;base64," + res.img;
          this.loginForm.uuid = res.uuid;
        } else {
          this.loginForm.code = '';
          this.loginForm.uuid = '';
        }
      }).catch(() => {
        this.captchaEnabled = true;
        this.codeUrl = '';
        this.loginForm.code = '';
        this.loginForm.uuid = '';
        this.msgError('验证码加载失败，请点击验证码区域重试');
      });
    },
    getCookie() {
      const username = Cookies.get("username");
      const rememberMe = Cookies.get('rememberMe')
      // 删除旧版本曾保存的可还原密码 Cookie；只保留账号名。
      Cookies.remove('password')
      this.loginForm = {
        ...this.loginForm,
        username: username === undefined ? this.loginForm.username : username,
        password: "",
        rememberMe: rememberMe === 'true'
      };
    },
    handleLogin() {
      this.$refs.loginForm.validate(valid => {
        if (valid) {
          this.loading = true;
          Cookies.remove('password')
          if (this.loginForm.rememberMe) {
            Cookies.set("username", this.loginForm.username, { expires: 30 });
            Cookies.set('rememberMe', 'true', { expires: 30 });
          } else {
            Cookies.remove("username");
            Cookies.remove('rememberMe');
          }
          this.$store.dispatch("Login", this.loginForm)
            .then(() => this.$store.dispatch("GetInfo"))
            .then(({ clientType }) => {
              this.loading = false;
              const redirect = this.$route.query.redirect;
              const merchant = clientType === 'merchant';
              if (typeof redirect === 'string' && /^\/(?![\/\\])/.test(redirect)) {
                const destination = this.$router.resolve(redirect);
                if (Boolean(destination.meta.merchant) === merchant && !['/login', '/register'].includes(destination.path)) {
                  this.$router.replace(destination.fullPath);
                  return;
                }
              }
              this.$router.replace(merchant ? '/merchant/products' : '/index');
            })
            .catch(() => {
              // 登录成功但用户资料加载失败时清除令牌，避免停留在不完整的登录状态。
              this.$store.dispatch('FedLogOut').finally(() => {
                this.loading = false;
                this.getCode();
              });
            });
        }
      });
    }
  }
};
</script>

<style scoped>
.login-role { display: flex; margin: 0 0 18px; }
.login-role :deep(.el-radio-button) { flex: 1; }
.login-role :deep(.el-radio-button__inner) { width: 100%; }
</style>
