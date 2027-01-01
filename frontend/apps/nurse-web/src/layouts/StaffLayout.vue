<template>
  <el-container class="staff-layout">
    <el-aside width="208px" class="sidebar">
      <div class="brand">
        <div class="brand-icon">随</div>
        <div>
          <div class="brand-name">随访工作台</div>
          <div class="brand-sub">医护端</div>
        </div>
      </div>

      <el-menu :default-active="activeMenu" router class="side-menu">
        <el-menu-item index="/">工作台</el-menu-item>
        <el-menu-item index="/episodes">患者管理</el-menu-item>
      </el-menu>

      <div class="sidebar-note">
        <span>M0 演示环境</span>
        <small>虚构数据 · 无真实诊疗</small>
      </div>
    </el-aside>

    <el-container class="content-shell">
      <el-header class="topbar">
        <div class="topbar-title">{{ pageTitle }}</div>
        <div class="topbar-actions">
          <div class="identity" v-if="session.me">
            <span class="role-dot"></span>
            <span>{{ roleLabel }} · {{ session.me.displayName }}</span>
          </div>

          <el-select
            v-if="session.me?.roleSwitchEnabled"
            :model-value="session.me?.username"
            size="small"
            class="role-select"
            placeholder="切换演示角色"
            :loading="switchingRole"
            @change="onSwitchRole"
          >
            <el-option label="林晓梅 / nurse01" value="nurse01" />
            <el-option label="周敏 / nurse02" value="nurse02" />
            <el-option label="管理员 / admin01" value="admin01" />
          </el-select>

          <el-button
            v-if="session.me?.demoEnabled"
            size="small"
            type="warning"
            plain
            :loading="resetting"
            @click="onResetDemo"
          >
            重置演示数据
          </el-button>
          <el-button size="small" tag="a" href="/m/" target="_blank">打开患者端</el-button>
          <el-button size="small" @click="onLogout">退出</el-button>
        </div>
      </el-header>

      <el-main class="main-content">
        <RouterView />
      </el-main>

      <el-footer class="layout-footer">
        <span class="compliance-text">
          演示环境：全部患者数据为虚构，通知与回访为模拟，不提供医疗诊断或治疗建议。
        </span>
      </el-footer>
    </el-container>
  </el-container>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { RouterView, useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { errorMessage } from '@followup/shared'
import {
  logoutStaff,
  resetDemo,
  session,
  switchStaffRole
} from '../session'

const route = useRoute()
const router = useRouter()
const switchingRole = ref(false)
const resetting = ref(false)

const activeMenu = computed(() => (route.path.startsWith('/episodes') ? '/episodes' : '/'))

const pageTitle = computed(() => {
  if (route.name === 'episodes') {
    return '患者管理'
  }
  if (route.name === 'episode-detail') {
    return '患者档案'
  }
  return '工作台'
})

const roleLabel = computed(() => {
  switch (session.me?.role) {
    case 'ADMIN':
      return '系统管理员'
    case 'HEAD_NURSE':
      return '护士长'
    case 'NURSE':
      return '随访护士'
    default:
      return session.me?.role || ''
  }
})

async function onSwitchRole(targetUsername: string) {
  switchingRole.value = true
  try {
    await switchStaffRole(String(targetUsername))
    ElMessage.success('已切换演示角色')
    window.setTimeout(() => window.location.reload(), 350)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    switchingRole.value = false
  }
}

async function onResetDemo() {
  try {
    await ElMessageBox.confirm(
      '重置后当前演示数据会被清空，并恢复为 10 位初始虚构患者。是否继续？',
      '重置演示数据',
      {
        type: 'warning',
        confirmButtonText: '确认重置',
        cancelButtonText: '取消'
      }
    )
  } catch {
    return
  }

  resetting.value = true
  try {
    await resetDemo()
    ElMessage.success('已恢复 10 位初始虚构患者数据')
    window.setTimeout(() => window.location.reload(), 400)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    resetting.value = false
  }
}

async function onLogout() {
  try {
    await logoutStaff()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    await router.replace('/login')
  }
}
</script>

<style scoped>
.staff-layout {
  min-height: 100vh;
  background: #f4f7fb;
}

.sidebar {
  display: flex;
  flex-direction: column;
  min-height: 100vh;
  background: linear-gradient(180deg, #142a48 0%, #17365d 58%, #19446f 100%);
  color: #fff;
}

.brand {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 22px 18px 20px;
}

.brand-icon {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: 9px;
  background: #3b82e6;
  color: #fff;
  font-weight: 800;
}

.brand-name {
  font-size: 16px;
  font-weight: 700;
  letter-spacing: 0.04em;
}

.brand-sub {
  margin-top: 3px;
  color: #9eb9db;
  font-size: 11px;
}

.side-menu {
  border-right: 0;
  background: transparent;
}

.side-menu :deep(.el-menu-item) {
  height: 46px;
  margin: 3px 10px;
  border-radius: 8px;
  color: #c7d8ee;
}

.side-menu :deep(.el-menu-item:hover) {
  background: rgba(255, 255, 255, 0.08);
  color: #fff;
}

.side-menu :deep(.el-menu-item.is-active) {
  background: rgba(88, 158, 255, 0.24);
  color: #fff;
  font-weight: 700;
}

.sidebar-note {
  display: flex;
  flex-direction: column;
  gap: 4px;
  margin: auto 18px 20px;
  padding: 12px;
  border: 1px solid rgba(153, 191, 235, 0.24);
  border-radius: 9px;
  color: #d3e4f8;
  font-size: 12px;
}

.sidebar-note small {
  color: #8faacb;
}

.content-shell {
  min-width: 0;
}

.topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  min-height: 66px;
  border-bottom: 1px solid #e4ebf4;
  background: rgba(255, 255, 255, 0.94);
}

.topbar-title {
  color: #213651;
  font-size: 17px;
  font-weight: 700;
}

.topbar-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  flex-wrap: wrap;
  gap: 9px;
}

.topbar-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}

.identity {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  color: #4d6079;
  font-size: 13px;
  white-space: nowrap;
}

.role-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #32a574;
}

.role-select {
  width: 150px;
}

.main-content {
  padding: 0;
  background: #f4f7fb;
}

.layout-footer {
  display: flex;
  align-items: center;
  min-height: 42px;
  border-top: 1px solid #e7edf5;
  background: #fbfdff;
}

@media (max-width: 1180px) {
  .identity {
    display: none;
  }
}

@media (max-width: 900px) {
  .sidebar {
    display: none;
  }

  .topbar {
    height: auto;
    padding-top: 10px;
    padding-bottom: 10px;
  }

  .topbar-actions {
    justify-content: flex-start;
  }
}
</style>
