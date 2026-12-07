<template>
  <main class="auth-page">
    <el-form ref="registerRef" :model="registerForm" :rules="registerRules" class="auth-card">
      <span class="auth-brand">ESHOP 管理台</span>
      <h1 class="auth-title">注册账号</h1>
      <el-form-item prop="username">
        <el-input v-model="registerForm.username" type="text" size="large" auto-complete="off" label="账号" placeholder="账号">
          <template #prefix><svg-icon icon-class="user" class="el-input__icon input-icon" /></template>
        </el-input>
      </el-form-item>
      <el-form-item prop="password">
        <el-input v-model="registerForm.password" type="password" size="large" auto-complete="off" label="密码" placeholder="密码"
          @keyup.enter="handleRegister">

          <template #prefix><svg-icon icon-class="password" class="el-input__icon input-icon" /></template>
        </el-input>
      </el-form-item>
      <el-form-item prop="confirmPassword">
        <el-input v-model="registerForm.confirmPassword" type="password" size="large" auto-complete="off"
          label="确认密码" placeholder="确认密码" @keyup.enter="handleRegister">

          <template #prefix><svg-icon icon-class="password" class="el-input__icon input-icon" /></template>
        </el-input>
      </el-form-item>
      <el-form-item prop="code" v-if="captchaEnabled">
        <div class="auth-captcha">
          <el-input size="large" v-model="registerForm.code" auto-complete="off" label="验证码" placeholder="验证码"
          @keyup.enter="handleRegister">

          <template #prefix><svg-icon icon-class="validCode" class="el-input__icon input-icon" /></template>
        </el-input>
          <button type="button" class="captcha-refresh" aria-label="刷新验证码" @click="getCode">
            <img v-if="codeUrl" :src="codeUrl" alt="验证码" />
            <span v-else>重新加载</span>
          </button>
        </div>
      </el-form-item>
      <el-form-item>
        <el-button :loading="loading" size="large" type="primary" class="auth-submit" @click.prevent="handleRegister">
          <span v-if="!loading">注 册</span>
          <span v-else>注 册 中...</span>
        </el-button>
        <div class="auth-switch">
          <router-link :to="'/login'">使用已有账户登录</router-link>
        </div>
      </el-form-item>
    </el-form>
  </main>
</template>

<script setup>
import { ElMessageBox } from "element-plus";
import { getCodeImg, register } from "@/api/login";

const router = useRouter();
const { proxy } = getCurrentInstance();

const registerForm = ref({
  username: "",
  password: "",
  confirmPassword: "",
  code: "",
  uuid: ""
});

const equalToPassword = (rule, value, callback) => {
  if (registerForm.value.password !== value) {
    callback(new Error("两次输入的密码不一致"));
  } else {
    callback();
  }
};

const registerRules = {
  username: [
    { required: true, trigger: "blur", message: "请输入您的账号" },
    { min: 2, max: 20, message: "用户账号长度必须介于 2 和 20 之间", trigger: "blur" }
  ],
  password: [
    { required: true, trigger: "blur", message: "请输入您的密码" },
    { min: 5, max: 20, message: "用户密码长度必须介于 5 和 20 之间", trigger: "blur" },
    { pattern: /^[^<>"'|\\]+$/, message: "不能包含非法字符：< > \" ' \\\ |", trigger: "blur" }
  ],
  confirmPassword: [
    { required: true, trigger: "blur", message: "请再次输入您的密码" },
    { required: true, validator: equalToPassword, trigger: "blur" }
  ],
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
const captchaEnabled = ref(true);

function handleRegister() {
  proxy.$refs.registerRef.validate(valid => {
    if (valid) {
      loading.value = true;
      register(registerForm.value).then(res => {
        const username = registerForm.value.username;
        ElMessageBox.alert("恭喜你，您的账号 " + username + " 注册成功！", "系统提示", {
          type: "success",
        }).then(() => {
          router.push("/login");
        }).catch(() => { });
      }).catch(() => {
        loading.value = false;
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
      registerForm.value.uuid = res.uuid;
    } else {
      registerForm.value.code = "";
      registerForm.value.uuid = "";
    }
  }).catch(() => {
    captchaEnabled.value = true;
    codeUrl.value = "";
    registerForm.value.code = "";
    registerForm.value.uuid = "";
    proxy.$modal.msgError("验证码加载失败，请点击验证码区域重试");
  });
}

getCode();
</script>
