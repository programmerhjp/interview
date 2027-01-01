<template>
  <main class="login-page">
    <div class="login-shell">
      <section class="brand-panel">
        <div class="brand-mark">随访工作台</div>
        <h1>让每一次随访<br />都有清楚的下一步</h1>
        <p>
          从患者填报、规则红线到护士处置，完整呈现院内随访协同闭环。
          当前为虚构数据演示环境。
        </p>
        <div class="brand-points">
          <span>规则红线即时识别</span>
          <span>AI 建议可核对</span>
          <span>处置记录全程留痕</span>
        </div>
      </section>

      <el-card class="login-card" shadow="never">
        <div class="login-heading">
          <div>
            <p class="eyebrow">医护端</p>
            <h2>登录随访工作台</h2>
          </div>
          <el-tag type="info" effect="plain">Day 2 演示</el-tag>
        </div>

        <el-alert
          v-if="reasonMessage"
          class="reason-alert"
          type="warning"
          :closable="false"
          show-icon
          :title="reasonMessage"
        />

        <el-form label-position="top" class="login-form" @submit.prevent>
          <el-form-item label="用户名">
            <el-input
              v-model="username"
              size="large"
              placeholder="请输入医护账号"
              autocomplete="username"
              @keyup.enter="onLogin"
            />
          </el-form-item>
          <el-form-item label="密码">
            <el-input
              v-model="password"
              size="large"
              type="password"
              show-password
              placeholder="请输入密码"
              autocomplete="current-password"
              @keyup.enter="onLogin"
            />
          </el-form-item>
          <el-button
            type="primary"
            size="large"
            class="login-button"
            :loading="loggingIn"
            @click="onLogin"
          >
            登录
          </el-button>
        </el-form>

        <el-divider>演示账号</el-divider>
        <div class="account-list">
          <span><b>nurse01</b> 林晓梅 · 随访护士</span>
          <span><b>nurse02</b> 周敏 · 随访护士</span>
          <span><b>admin01</b> 系统管理员 · 全院数据</span>
          <span class="password-hint">统一演示密码：<code>Demo@123456</code></span>
        </div>

        <div v-if="demoProfile" class="demo-switch">
          <div class="demo-title">
            <span>演示一键登录</span>
            <small>公开 health 接口检测到 demo profile</small>
          </div>
          <div class="demo-buttons">
            <el-button :loading="switchingRole === 'nurse01'" @click="onDemoLogin('nurse01')">
              林晓梅 / nurse01
            </el-button>
            <el-button :loading="switchingRole === 'nurse02'" @click="onDemoLogin('nurse02')">
              周敏 / nurse02
            </el-button>
            <el-button :loading="switchingRole === 'admin01'" @click="onDemoLogin('admin01')">
              管理员 / admin01
            </el-button>
          </div>
        </div>

        <div class="login-footer">
          <a href="/m/">前往患者端 H5</a>
          <span>无真实患者数据</span>
        </div>
      </el-card>
    </div>
    <p class="compliance-text login-compliance">
      演示环境：全部患者数据为虚构，通知与回访为模拟，不提供医疗诊断或治疗建议。
    </p>
  </main>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ApiError, errorMessage } from '@followup/shared'
import {
  demoProfileActive,
  loadHealth,
  loadSession,
  loginStaff,
  switchStaffRole
} from '../session'

const route = useRoute()
const router = useRouter()

const username = ref('')
const password = ref('')
const loggingIn = ref(false)
const switchingRole = ref('')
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
    ElMessage.warning('请输入用户名和密码')
    return
  }
  loggingIn.value = true
  try {
    await loginStaff(username.value.trim(), password.value)
    await router.replace(targetAfterLogin())
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    loggingIn.value = false
  }
}

async function onDemoLogin(targetUsername: string) {
  switchingRole.value = targetUsername
  try {
    await switchStaffRole(targetUsername)
    await router.replace(targetAfterLogin())
  } catch (error) {
    if (error instanceof ApiError && error.status === 404) {
      demoProfile.value = false
      ElMessage.warning('演示角色切换未开启')
    } else {
      ElMessage.error(errorMessage(error))
    }
  } finally {
    switchingRole.value = ''
  }
}

onMounted(async () => {
  if (route.query.reason === 'patient') {
    reasonMessage.value = '当前为患者会话，请切换医护账号登录。'
  }

  try {
    const health = await loadHealth()
    demoProfile.value = health.profile.split(',').map((item) => item.trim()).includes('demo')
  } catch {
    demoProfile.value = demoProfileActive()
  }

  try {
    const me = await loadSession()
    if (me?.actorType === 'PATIENT') {
      reasonMessage.value = '当前为患者会话，请切换医护账号登录。'
    }
  } catch {
    // A failed session check should not prevent the login form from being usable.
  }
})
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 14px;
  padding: 28px;
  background:
    radial-gradient(circle at 12% 18%, rgba(54, 126, 255, 0.16), transparent 30%),
    radial-gradient(circle at 88% 82%, rgba(30, 170, 150, 0.12), transparent 28%),
    linear-gradient(135deg, #edf4ff 0%, #f8fbff 54%, #edf8f5 100%);
}

.login-shell {
  width: min(1040px, 100%);
  display: grid;
  grid-template-columns: minmax(0, 1.1fr) minmax(360px, 0.9fr);
  gap: 34px;
  align-items: center;
}

.brand-panel {
  padding: 20px 12px 20px 4px;
}

.brand-mark {
  display: inline-flex;
  align-items: center;
  padding: 6px 11px;
  border-radius: 6px;
  background: rgba(31, 95, 191, 0.1);
  color: #1f5fbf;
  font-weight: 700;
  letter-spacing: 0.08em;
}

.brand-panel h1 {
  margin: 24px 0 16px;
  color: #142d4e;
  font-size: clamp(30px, 4vw, 46px);
  line-height: 1.25;
  letter-spacing: -0.02em;
}

.brand-panel p {
  max-width: 460px;
  margin: 0;
  color: #52647a;
  line-height: 1.85;
  font-size: 15px;
}

.brand-points {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 24px;
}

.brand-points span {
  padding: 7px 11px;
  border: 1px solid #cfdff6;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.58);
  color: #315a8d;
  font-size: 13px;
}

.login-card {
  border: 1px solid #e2ebf7;
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.94);
  box-shadow: 0 22px 50px rgba(40, 73, 116, 0.11);
}

.login-card :deep(.el-card__body) {
  padding: 26px 28px 22px;
}

.login-heading {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
  margin-bottom: 18px;
}

.eyebrow {
  margin: 0 0 5px;
  color: #3d76bb;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.1em;
}

.login-heading h2 {
  margin: 0;
  color: #182c46;
  font-size: 23px;
}

.reason-alert {
  margin-bottom: 16px;
}

.login-button {
  width: 100%;
}

.account-list {
  display: flex;
  flex-direction: column;
  gap: 5px;
  color: #53647a;
  font-size: 13px;
}

.account-list b {
  color: #27486f;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
}

.password-hint code {
  color: #354f6f;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
}

.demo-switch {
  margin-top: 17px;
  padding: 13px;
  border: 1px solid #dbe7f7;
  border-radius: 10px;
  background: #f6faff;
}

.demo-title {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  align-items: baseline;
  margin-bottom: 10px;
  color: #294d7c;
  font-size: 13px;
  font-weight: 700;
}

.demo-title small {
  color: #7c8da3;
  font-weight: 400;
}

.demo-buttons {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.demo-buttons :deep(.el-button + .el-button) {
  margin-left: 0;
}

.login-footer {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  margin-top: 18px;
  padding-top: 13px;
  border-top: 1px solid #edf1f6;
  color: #8491a2;
  font-size: 12px;
}

.login-footer a {
  color: #3067aa;
  text-decoration: none;
}

.login-compliance {
  text-align: center;
}

@media (max-width: 860px) {
  .login-page {
    padding: 18px;
    justify-content: flex-start;
  }

  .login-shell {
    grid-template-columns: 1fr;
    max-width: 520px;
  }

  .brand-panel {
    padding: 4px 4px 0;
  }

  .brand-panel h1 {
    margin: 13px 0 8px;
    font-size: 28px;
  }

  .brand-panel p,
  .brand-points {
    display: none;
  }
}
</style>
