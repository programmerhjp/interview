<template>
  <main class="login-page">
    <section class="login-hero">
      <p class="eyebrow">随访工作台 · 患者端</p>
      <h1>您的随访提醒</h1>
      <p>及时完成问卷和体征打卡，让医护人员了解您的最新情况。</p>
    </section>

    <section class="login-panel">
      <div v-if="reasonMessage" class="login-alert">{{ reasonMessage }}</div>

      <van-cell-group inset class="login-fields">
        <van-field
          v-model="username"
          label="账号"
          placeholder="请输入患者账号"
          autocomplete="username"
          clearable
          @keyup.enter="onLogin"
        />
        <van-field
          v-model="password"
          label="密码"
          type="password"
          placeholder="请输入密码"
          autocomplete="current-password"
          @keyup.enter="onLogin"
        />
      </van-cell-group>

      <div class="login-actions">
        <van-button type="primary" block round :loading="loggingIn" @click="onLogin">
          登录
        </van-button>

        <template v-if="demoProfile">
          <div class="demo-title">演示快捷入口</div>
          <van-button
            type="primary"
            plain
            block
            round
            :loading="switching"
            @click="onDemoLogin"
          >
            一键体验演示患者（张建国 / patient01）
          </van-button>
          <p class="demo-hint">演示密码：Demo@123456</p>
        </template>
      </div>

      <div class="switch-link">
        <a href="/">切换到医护端</a>
      </div>
    </section>

    <ComplianceFooter />
  </main>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showToast } from 'vant'
import { ApiError, errorMessage, getHealth, isDemoProfile } from '@followup/shared'
import {
  loadPatientSession,
  loginDemoPatient,
  loginPatient
} from '../session'
import ComplianceFooter from '../components/ComplianceFooter.vue'

const route = useRoute()
const router = useRouter()

const username = ref('')
const password = ref('')
const loggingIn = ref(false)
const switching = ref(false)
const demoProfile = ref(false)
const reasonMessage = ref('')

function targetAfterLogin(): string {
  const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
  if (!redirect.startsWith('/') || redirect.startsWith('//') || redirect === '/login') {
    return '/'
  }
  return redirect
}

async function onLogin() {
  if (!username.value.trim() || !password.value) {
    showToast('请输入账号和密码')
    return
  }
  loggingIn.value = true
  try {
    await loginPatient(username.value.trim(), password.value)
    await router.replace(targetAfterLogin())
  } catch (error) {
    showToast(errorMessage(error))
  } finally {
    loggingIn.value = false
  }
}

async function onDemoLogin() {
  switching.value = true
  try {
    await loginDemoPatient()
    await router.replace(targetAfterLogin())
  } catch (error) {
    if (error instanceof ApiError && error.status === 404) {
      demoProfile.value = false
      showToast('演示一键登录未开启')
    } else {
      showToast(errorMessage(error))
    }
  } finally {
    switching.value = false
  }
}

onMounted(async () => {
  if (route.query.reason === 'staff') {
    reasonMessage.value = '当前为医护会话，请登录患者账号。'
  }

  try {
    const health = await getHealth()
    demoProfile.value = isDemoProfile(health.profile)
  } catch {
    demoProfile.value = false
  }

  try {
    const me = await loadPatientSession()
    if (me?.actorType === 'STAFF') {
      reasonMessage.value = '当前为医护会话，请登录患者账号。'
    }
  } catch {
    // The login form remains usable even if the session probe fails.
  }
})
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  padding: 30px 16px 24px;
  background:
    radial-gradient(circle at 90% 6%, rgba(111, 179, 255, 0.26), transparent 34%),
    linear-gradient(180deg, #e8f4ff 0%, #f6faff 32%, #f7f8fa 68%);
}

.login-hero {
  padding: 12px 10px 24px;
}

.eyebrow {
  margin: 0 0 10px;
  color: #3275c8;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.08em;
}

.login-hero h1 {
  margin: 0 0 10px;
  color: #16385e;
  font-size: 30px;
  line-height: 1.3;
}

.login-hero p:last-child {
  margin: 0;
  color: #60758e;
  line-height: 1.75;
  font-size: 14px;
}

.login-panel {
  padding: 18px 4px 8px;
}

.login-alert {
  margin-bottom: 12px;
  padding: 10px 12px;
  border: 1px solid #f3dcb3;
  border-radius: 9px;
  background: #fff8eb;
  color: #966525;
  font-size: 13px;
  line-height: 1.6;
}

.login-fields {
  margin: 0 0 14px !important;
  border: 1px solid #e1eaf5;
  border-radius: 12px;
  overflow: hidden;
  background: #fff;
}

.login-actions {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 0 2px;
}

.demo-title {
  margin-top: 6px;
  color: #63748a;
  font-size: 12px;
  text-align: center;
}

.demo-hint {
  margin: 0;
  color: #93a0b0;
  font-size: 12px;
  text-align: center;
}

.switch-link {
  margin-top: 18px;
  text-align: center;
}

.switch-link a {
  color: #3972b5;
  font-size: 13px;
  text-decoration: none;
}
</style>
