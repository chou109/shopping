<template>
  <main class="auth-page" :data-role="loginForm.clientType">
    <div class="auth-shell">
      <aside class="auth-story" aria-hidden="true">
        <strong>{{ loginForm.clientType === 'merchant' ? '打理你的店铺' : '好物，慢慢逛' }}</strong>
        <p>{{ loginForm.clientType === 'merchant' ? '管理商品、处理订单，及时回应顾客。' : '从收藏的好物，逛到心仪的店铺。' }}</p>
        <div class="auth-illustration" :key="loginForm.clientType"></div>
      </aside>
      <el-form ref="loginForm" :model="loginForm" :rules="loginRules" class="auth-card">
        <a :href="storefront" class="auth-brand">ESHOP</a>
        <h1 class="auth-title">{{ loginForm.clientType === 'merchant' ? '商家登录' : '欢迎回来' }}</h1>
        <el-alert v-if="$route.query.expired === '1'" title="登录交接已失效，请重新登录。" type="warning" :closable="false" />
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
          <el-input v-model="loginForm.password" type="password" show-password label="密码" aria-label="密码" autocomplete="current-password" placeholder="密码" @keyup.enter="handleLogin">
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
    </div>
  </main>
</template>

<script>
import { getCodeImg, login } from "@/api/login";
import { continueLogin, storefrontUrl } from '@/utils/workspaceNavigation'
import Cookies from "js-cookie";

export default {
  name: "Login",
  data() {
    return {
      codeUrl: "",
      storefront: storefrontUrl(),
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
      if (this.loading) return;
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
          const { username, password, code, uuid, clientType } = this.loginForm;
          login(username.trim(), password, code, uuid, clientType)
            .then(({ data }) => continueLogin(clientType, data.state, this.$route.query.redirect))
            .catch(() => {
              this.loading = false;
              this.getCode();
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
