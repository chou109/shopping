<template>
  <main class="auth-page" data-role="user">
    <div class="auth-shell">
      <aside class="auth-story" aria-hidden="true">
        <strong>开启你的收藏夹</strong>
        <p>关注店铺，收藏心仪的好物。</p>
        <div class="auth-illustration"></div>
      </aside>
      <form class="auth-card" @submit.prevent="handleRegister">
        <a :href="storefront" class="auth-brand">ESHOP</a>
        <h1 class="auth-title">注册商城账号</h1>

        <!-- 用户名 -->
        <div class="form-item">
          <div class="input-wrapper">
            <el-icon class="input-icon">
              <User />
            </el-icon>
            <input ref="usernameInput" v-model="registerForm.username" type="text" aria-label="用户名" placeholder="请输入用户名（2-20位字符）"
              :disabled="loading" @input="onUsernameInput" autocomplete="username" class="custom-input" />
          </div>
          <div v-if="errors.username" class="error-message">{{ errors.username }}</div>
        </div>

        <!-- 密码 -->
        <div class="form-item">
          <div class="input-wrapper">
            <el-icon class="input-icon">
              <Lock />
            </el-icon>
            <input ref="passwordInput" v-model="registerForm.password" :type="showPassword ? 'text' : 'password'"
              aria-label="密码"
              placeholder="请输入密码（5-20位字符）" :disabled="loading" @input="onPasswordInput" autocomplete="new-password"
              class="custom-input" />
            <button type="button" class="password-toggle" :aria-label="showPassword ? '隐藏密码' : '显示密码'"
              :aria-pressed="showPassword" @click="showPassword = !showPassword">
              <el-icon><Hide v-if="showPassword" /><View v-else /></el-icon>
            </button>
          </div>
          <div v-if="errors.password" class="error-message">{{ errors.password }}</div>
        </div>

        <!-- 确认密码 -->
        <div class="form-item">
          <div class="input-wrapper">
            <el-icon class="input-icon">
              <Lock />
            </el-icon>
            <input ref="confirmPasswordInput" v-model="registerForm.confirmPassword"
              :type="showConfirmPassword ? 'text' : 'password'" aria-label="确认密码"
              placeholder="请再次输入密码" :disabled="loading"
              @input="onConfirmPasswordInput" autocomplete="new-password" class="custom-input" />
            <button type="button" class="password-toggle" :aria-label="showConfirmPassword ? '隐藏确认密码' : '显示确认密码'"
              :aria-pressed="showConfirmPassword" @click="showConfirmPassword = !showConfirmPassword">
              <el-icon><Hide v-if="showConfirmPassword" /><View v-else /></el-icon>
            </button>
          </div>
          <div v-if="errors.confirmPassword" class="error-message">{{ errors.confirmPassword }}</div>
        </div>

        <!-- 验证码 -->
        <div v-if="captchaEnabled" class="form-item">
          <div class="auth-captcha">
            <div class="input-wrapper">
              <el-icon class="input-icon">
                <Key />
              </el-icon>
              <input ref="codeInput" v-model="registerForm.code" type="text" aria-label="验证码" placeholder="请输入验证码" :disabled="loading"
                @input="onCodeInput" autocomplete="off" class="custom-input" />
            </div>
              <button type="button" class="register-code-button" aria-label="刷新验证码"
                :disabled="loading" :title="loading ? '正在加载...' : '点击刷新验证码'" @click="getCode">
                <img v-if="codeUrl" :src="codeUrl" alt="验证码" />
                <span v-else>重新加载</span>
              </button>
          </div>
          <div v-if="errors.code" class="error-message">{{ errors.code }}</div>
        </div>

        <!-- 协议 -->
        <div class="form-item">
          <div class="agreement-checkbox">
            <label class="agreement-control">
              <input type="checkbox" v-model="registerForm.agreed" :disabled="loading" class="checkbox-input" />
              我已阅读并同意
            </label>
            <button type="button" class="agreement-link" @click="showAgreement">《用户注册协议》</button>
          </div>
        </div>

        <!-- 注册按钮 -->
        <div class="form-item" style="width:100%;">
          <button type="submit" :disabled="loading || !registerForm.agreed" class="register-button"
            :class="{ 'loading': loading }">
            <span v-if="!loading">立即注册</span>
            <span v-else class="loading-text">
              <span class="loading-spinner"></span>注册中...
            </span>
          </button>
        </div>

        <!-- 登录链接 -->
        <div class="auth-switch">
          已有账号？
          <router-link to="/login">立即登录</router-link>
        </div>
      </form>
    </div>
  </main>
</template>

<script setup>
import { ref, onMounted, nextTick } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { User, Lock, Key, View, Hide } from '@element-plus/icons-vue'
import { getCodeImg, register } from '@/api/login'
import { storefrontUrl } from '@/utils/workspaceNavigation'

const storefront = storefrontUrl()

const router = useRouter()

// 使用简单的响应式对象
const registerForm = ref({
  username: '',
  password: '',
  confirmPassword: '',
  code: '',
  uuid: '',
  agreed: false
})

const errors = ref({
  username: '',
  password: '',
  confirmPassword: '',
  code: ''
})

const showPassword = ref(false)
const showConfirmPassword = ref(false)
const codeUrl = ref('')
const captchaEnabled = ref(true)
const loading = ref(false)

// 输入处理函数
const onUsernameInput = (e) => {
  const value = e.target.value
  registerForm.value.username = value
  validateUsername()
}

const onPasswordInput = (e) => {
  const value = e.target.value
  registerForm.value.password = value
  validatePassword()
}

const onConfirmPasswordInput = (e) => {
  const value = e.target.value
  registerForm.value.confirmPassword = value
  validateConfirmPassword()
}

const onCodeInput = (e) => {
  const value = e.target.value
  registerForm.value.code = value
  validateCode()
}

// 验证函数
const validateUsername = () => {
  const value = registerForm.value.username
  if (!value || value.trim() === '') {
    errors.value.username = '请输入用户名'
    return false
  } else if (value.length < 2 || value.length > 20) {
    errors.value.username = '用户名长度在 2 到 20 个字符'
    return false
  } else if (!/^[a-zA-Z0-9_]{2,20}$/.test(value)) {
    errors.value.username = '用户名只能包含字母、数字和下划线'
    return false
  }
  errors.value.username = ''
  return true
}

const validatePassword = () => {
  const value = registerForm.value.password
  if (!value) {
    errors.value.password = '请输入密码'
    return false
  } else if (value.length < 5 || value.length > 20) {
    errors.value.password = '密码长度在 5 到 20 个字符'
    return false
  }
  errors.value.password = ''
  return true
}

const validateConfirmPassword = () => {
  const value = registerForm.value.confirmPassword
  if (!value) {
    errors.value.confirmPassword = '请再次输入密码'
    return false
  } else if (value !== registerForm.value.password) {
    errors.value.confirmPassword = '两次输入密码不一致'
    return false
  }
  errors.value.confirmPassword = ''
  return true
}

const validateCode = () => {
  if (!captchaEnabled.value) {
    errors.value.code = ''
    return true
  }
  const value = registerForm.value.code
  if (!value || value.trim() === '') {
    errors.value.code = '请输入验证码'
    return false
  }
  errors.value.code = ''
  return true
}

// 获取验证码
async function getCode() {
  if (loading.value) return

  try {
    loading.value = true
    const res = await getCodeImg()
    captchaEnabled.value = res?.captchaEnabled === undefined ? true : Boolean(res.captchaEnabled)
    codeUrl.value = ''
    if (captchaEnabled.value) {
      if (!res.img || !res.uuid) throw new Error('验证码响应无效')
      codeUrl.value = "data:image/gif;base64," + res.img
      registerForm.value.uuid = res.uuid
    } else {
      registerForm.value.uuid = ''
    }
    registerForm.value.code = ''
    errors.value.code = ''
  } catch {
    captchaEnabled.value = true
    codeUrl.value = ''
    registerForm.value.uuid = ''
    registerForm.value.code = ''
    ElMessage.error('获取验证码失败，请重试')
  } finally {
    loading.value = false
  }
}

// 显示用户协议
function showAgreement() {
  ElMessageBox.alert(
    `用户注册协议\n\n
    1. 用户注册成功后，即成为本站的正式用户\n
    2. 用户应妥善保管账号和密码\n
    3. 用户不得利用本站从事任何非法活动\n
    4. 本站有权根据实际情况修改本协议\n`,
    '用户注册协议',
    {
      confirmButtonText: '我知道了',
      customClass: 'agreement-dialog',
      draggable: true
    }
  )
}

// 处理注册
async function handleRegister() {
  // 验证所有字段
  const isValid = [
    validateUsername(),
    validatePassword(),
    validateConfirmPassword(),
    validateCode()
  ].every(v => v)

  if (!isValid) {
    ElMessage.warning('请检查表单输入')
    return
  }

  if (!registerForm.value.agreed) {
    ElMessage.warning('请先同意用户注册协议')
    return
  }

  try {
    loading.value = true

    const res = await register({
      username: registerForm.value.username,
      password: registerForm.value.password,
      code: registerForm.value.code,
      uuid: registerForm.value.uuid
    })

    if (res.code === 200) {
      ElMessage.success('注册成功，正在跳转到登录页')
      router.replace('/login')
    } else {
      ElMessage.error(res.msg || '注册失败')
      getCode()
    }
  } catch (error) {
    console.error('注册失败:', error)
    ElMessage.error(error.message || '注册失败，请重试')
    getCode()
  } finally {
    loading.value = false
  }
}

onMounted(getCode)
</script>

<style scoped>
.input-wrapper {
  position: relative;
  min-height: 40px;
  border: 1px solid var(--shop-line);
  border-radius: 8px;
  display: flex;
  align-items: center;
  padding: 0 15px;
  transition: all 0.3s ease;
}

.input-wrapper:focus-within {
  border-color: var(--shop-accent);
  box-shadow: 0 0 0 1px var(--shop-accent);
}

.input-icon {
  margin-right: 10px;
  color: #c0c4cc;
}

.custom-input {
  flex: 1;
  min-width: 0;
  min-height: 38px;
  border: none;
  outline: none;
  caret-color: var(--shop-accent);
  font-size: 14px;
  color: #606266;
  background: transparent;
}

.custom-input:disabled {
  background-color: #f5f7fa;
  cursor: not-allowed;
}

.custom-input::placeholder {
  color: #c0c4cc;
}

.password-toggle {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: none;
  width: 32px;
  height: 32px;
  padding: 0;
  border: 0;
  background: transparent;
  font: inherit;
  cursor: pointer;
  color: #c0c4cc;
  transition: color 0.3s ease;
}

.password-toggle:hover {
  color: var(--shop-accent);
}

.password-toggle:focus-visible {
  border-radius: 4px;
  outline: 2px solid var(--shop-accent);
  outline-offset: 2px;
}

.error-message {
  color: #f56c6c;
  font-size: 12px;
  margin-top: 4px;
  margin-left: 15px;
}

.agreement-checkbox {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  font-size: 14px;
  color: #606266;
}

.agreement-control {
  display: inline-flex;
  align-items: center;
  cursor: pointer;
}

.checkbox-input {
  width: 16px;
  height: 16px;
  margin: 0 8px 0 0;
  accent-color: var(--shop-accent);
  cursor: pointer;
}

.agreement-link {
  color: var(--shop-accent);
  margin-left: 4px;
  padding: 0;
  border: 0;
  background: transparent;
  font: inherit;
  cursor: pointer;
}

.agreement-link:focus-visible {
  outline: 2px solid var(--shop-accent);
  outline-offset: 2px;
}

.agreement-link:hover {
  text-decoration: underline;
}

.register-button {
  width: 100%;
  height: 40px;
  background: var(--shop-accent);
  color: white;
  border: none;
  border-radius: 8px;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.3s ease;
}

.register-button:hover:not(:disabled) {
  background: var(--shop-accent-strong);
  transform: translateY(-1px);
}

.register-button:disabled {
  background: #c0c4cc;
  cursor: not-allowed;
}

.register-button.loading {
  opacity: 0.8;
}

.loading-text {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
}

.loading-spinner {
  width: 16px;
  height: 16px;
  border: 2px solid rgba(255, 255, 255, 0.3);
  border-radius: 50%;
  border-top-color: white;
  animation: spin 1s linear infinite;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

</style>
