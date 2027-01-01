<template>
  <main class="patient-page">
    <section class="welcome-card">
      <div class="welcome-head">
        <div>
          <p class="brand-line">随访工作台 · 患者端</p>
          <h1>您好，{{ patientSession.me?.displayName || '患者' }}</h1>
        </div>
        <button class="logout-button" type="button" @click="onLogout">
          退出
        </button>
      </div>
      <p class="welcome-copy">
        今天和明天共有 <strong>{{ tasks.length }}</strong> 项待办，请按截止时间完成。
      </p>
      <p class="welcome-tip">您的每次反馈都会同步给责任护士。</p>
    </section>

    <div v-if="loading" class="loading-wrap">
      <van-loading color="#2d7ad6" vertical>正在加载待办…</van-loading>
    </div>

    <div v-else-if="error" class="empty-wrap">
      <van-empty image="network" :description="error">
        <van-button type="primary" size="small" round @click="load">重新加载</van-button>
      </van-empty>
    </div>

    <template v-else>
      <div class="section-head">
        <span>待办任务</span>
        <small>{{ tasks.length }} 项</small>
      </div>

      <div v-if="tasks.length === 0" class="empty-wrap">
        <van-empty description="今天和明天暂无待完成任务，请保持良好作息">
          <van-button type="primary" plain size="small" round @click="router.push('/history')">
            查看历史记录
          </van-button>
        </van-empty>
      </div>

      <div v-else class="task-list">
        <article
          v-for="task in tasks"
          :key="task.id"
          class="task-card"
          :class="{ 'task-overdue': task.status === 'OVERDUE' }"
        >
          <div class="task-card-head">
            <div class="task-tags">
              <van-tag :type="tagType(toneFor('taskType', task.taskType))" plain>
                {{ labelFor('taskType', task.taskType) }}
              </van-tag>
              <van-tag
                v-if="urgencyOf(task)"
                :type="urgencyOf(task)?.type"
                effect="dark"
              >
                {{ urgencyOf(task)?.label }}
              </van-tag>
            </div>
            <span class="due-time">{{ formatDateTime(task.dueAt) }}</span>
          </div>

          <h2>{{ task.title }}</h2>
          <div class="task-footer">
            <span class="node-code">{{ task.nodeCode }}</span>
            <van-button type="primary" size="small" round @click="goTask(task.id)">
              去填写
            </van-button>
          </div>
        </article>
      </div>

      <ComplianceFooter />
    </template>

    <PatientTabbar />
  </main>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import {
  errorMessage,
  formatDateTime,
  getPatientToday,
  labelFor,
  shanghaiDateKey,
  todayShanghai,
  toneFor,
  type PatientTaskView
} from '@followup/shared'
import { logoutPatient, patientSession } from '../session'
import PatientTabbar from '../components/PatientTabbar.vue'
import ComplianceFooter from '../components/ComplianceFooter.vue'

const router = useRouter()
const tasks = ref<PatientTaskView[]>([])
const loading = ref(true)
const error = ref('')

function tagType(tone: ReturnType<typeof toneFor>) {
  return tone === 'info' ? 'default' : tone
}

function urgencyOf(task: PatientTaskView): {
  label: string
  type: 'danger' | 'warning' | 'primary'
} | null {
  if (task.status === 'OVERDUE' || new Date(task.dueAt).getTime() < Date.now()) {
    return { label: '已逾期，请尽快补填', type: 'danger' }
  }

  const dueKey = shanghaiDateKey(task.dueAt)
  const todayKey = todayShanghai()
  const tomorrowKey = shanghaiDateKey(Date.now() + 24 * 60 * 60 * 1000)

  if (dueKey === todayKey) {
    return { label: '今日截止', type: 'warning' }
  }
  if (dueKey === tomorrowKey) {
    return { label: '明日待办', type: 'primary' }
  }
  return null
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    tasks.value = await getPatientToday()
  } catch (requestError) {
    error.value = errorMessage(requestError)
    showToast(error.value)
  } finally {
    loading.value = false
  }
}

function goTask(taskId: number) {
  router.push(`/tasks/${taskId}`)
}

async function onLogout() {
  try {
    await logoutPatient()
  } catch (requestError) {
    showToast(errorMessage(requestError))
  } finally {
    await router.replace('/login')
  }
}

onMounted(load)
</script>

<style scoped>
.welcome-card {
  margin-bottom: 18px;
  padding: 20px 18px 18px;
  border-radius: 18px;
  background:
    radial-gradient(circle at 100% 0%, rgba(255, 255, 255, 0.22), transparent 34%),
    linear-gradient(135deg, #1f66bd 0%, #2f86dd 65%, #51a7ec 100%);
  color: #fff;
  box-shadow: 0 10px 24px rgba(39, 101, 177, 0.22);
}

.welcome-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
}

.brand-line {
  margin: 0 0 7px;
  color: rgba(255, 255, 255, 0.78);
  font-size: 12px;
  letter-spacing: 0.06em;
}

.logout-button {
  height: 30px;
  padding: 0 12px;
  border: 1px solid rgba(255, 255, 255, 0.62);
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.12);
  color: #fff;
  font-size: 12px;
  cursor: pointer;
}

.welcome-head h1 {
  margin: 0;
  font-size: 25px;
  font-weight: 700;
}

.welcome-copy {
  margin: 17px 0 6px;
  font-size: 14px;
  line-height: 1.6;
}

.welcome-copy strong {
  font-size: 21px;
}

.welcome-tip {
  margin: 0;
  color: rgba(255, 255, 255, 0.76);
  font-size: 12px;
}

.loading-wrap {
  display: grid;
  place-items: center;
  min-height: 240px;
}

.empty-wrap {
  padding: 10px 0 24px;
}

.section-head {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  margin: 0 2px 10px;
  color: #2b3f58;
  font-size: 16px;
  font-weight: 700;
}

.section-head small {
  color: #8a98aa;
  font-weight: 400;
}

.task-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.task-card {
  padding: 15px 15px 14px;
  border: 1px solid #e7edf5;
  border-left: 4px solid #4b8bd9;
  border-radius: 13px;
  background: #fff;
  box-shadow: 0 5px 14px rgba(36, 65, 102, 0.05);
}

.task-card.task-overdue {
  border-left-color: #d85858;
  background: linear-gradient(180deg, #fffafa 0%, #fff 100%);
}

.task-card-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 10px;
}

.task-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.due-time {
  flex-shrink: 0;
  color: #8d9aab;
  font-size: 11px;
}

.task-card h2 {
  margin: 12px 0 13px;
  color: #203651;
  font-size: 16px;
  line-height: 1.55;
}

.task-footer {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
}

.node-code {
  color: #9aa6b6;
  font-size: 11px;
  letter-spacing: 0.03em;
}
</style>
