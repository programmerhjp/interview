<template>
  <section class="page-container">
    <div class="page-heading">
      <div>
        <p class="eyebrow">WORKBENCH</p>
        <h1>随访工作台</h1>
        <p>优先处理高风险、逾期和待确认的异常事项，保持患者反馈有人跟进。</p>
      </div>
      <div class="refresh-bar">
        <span class="muted">上次更新：{{ lastUpdatedText }}</span>
        <el-button size="small" :loading="refreshing" @click="loadDashboard(false)">刷新</el-button>
      </div>
    </div>

    <div class="stat-grid">
      <el-card v-for="stat in stats" :key="stat.label" shadow="never" class="stat-card" :class="stat.tone">
        <div class="stat-label">{{ stat.label }}</div>
        <div class="stat-value">{{ stat.value }}</div>
        <div class="stat-hint">{{ stat.hint }}</div>
      </el-card>
    </div>

    <el-card class="queue-card" shadow="never">
      <template #header>
        <div class="queue-header">
          <div>
            <div class="section-title">异常优先队列</div>
            <div class="muted small-text">共 {{ filteredQueue.length }} 条待跟进事项</div>
          </div>
          <el-radio-group v-model="filter" size="small">
            <el-radio-button value="ALL">全部待跟进</el-radio-button>
            <el-radio-button value="HIGH">高危优先</el-radio-button>
            <el-radio-button value="RULE">规则红线</el-radio-button>
            <el-radio-button value="OVERDUE">逾期任务</el-radio-button>
            <el-radio-button value="AI">AI 待确认</el-radio-button>
          </el-radio-group>
        </div>
      </template>

      <el-table
        v-loading="loading"
        :data="filteredQueue"
        row-key="caseId"
        stripe
        empty-text="暂无待跟进事项"
        class="queue-table"
      >
        <el-table-column label="优先级" width="86">
          <template #default="{ row }">
            <el-tag :type="toneFor('priority', row.priority)" effect="dark" size="small">
              {{ labelFor('priority', row.priority) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="患者" min-width="136">
          <template #default="{ row }">
            <el-link type="primary" underline="never" @click="openEpisode(row.episodeId)">
              {{ row.patientName }}
            </el-link>
            <div class="patient-no">{{ row.patientNo }}</div>
          </template>
        </el-table-column>

        <el-table-column label="来源" width="104">
          <template #default="{ row }">
            <el-tag :type="toneFor('triggerSource', row.triggerSource)" effect="plain" size="small">
              {{ labelFor('triggerSource', row.triggerSource) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="事项" min-width="210" show-overflow-tooltip prop="title" />

        <el-table-column label="事项状态" width="98">
          <template #default="{ row }">
            <el-tag :type="toneFor('caseStatus', row.status)" effect="plain" size="small">
              {{ labelFor('caseStatus', row.status) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="AI 状态" width="142">
          <template #default="{ row }">
            <span v-if="aiState(row).label === '-'" class="muted">-</span>
            <el-tag v-else :type="aiState(row).tone" effect="light" size="small">
              {{ aiState(row).label }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="产生时间" width="148">
          <template #default="{ row }">{{ formatDateTime(row.openedAt) }}</template>
        </el-table-column>

        <el-table-column label="操作" width="98" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="openCase(row.caseId)">立即处理</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <CaseDetailDrawer
      v-model="drawerVisible"
      :case-id="activeCaseId"
      @changed="loadDashboard(true)"
    />
  </section>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  aiWorkbenchState,
  errorMessage,
  formatDateTime,
  getDashboard,
  labelFor,
  toneFor,
  type CaseQueueItem,
  type DashboardResponse
} from '@followup/shared'
import CaseDetailDrawer from '../components/CaseDetailDrawer.vue'

type FilterKey = 'ALL' | 'HIGH' | 'RULE' | 'OVERDUE' | 'AI'

const router = useRouter()
const data = ref<DashboardResponse | null>(null)
const loading = ref(false)
const refreshing = ref(false)
const lastUpdated = ref<Date | null>(null)
const filter = ref<FilterKey>('ALL')
const drawerVisible = ref(false)
const activeCaseId = ref<number | null>(null)

let timer: number | undefined

const stats = computed(() => {
  const value = data.value
  const due = value?.todayDueCount ?? 0
  const completed = value?.todayCompletedCount ?? 0
  const rate = due > 0 ? `${Math.round((completed / due) * 100)}%` : '—'
  return [
    { label: '今日应完成', value: due, hint: '按计划今日到期', tone: 'blue' },
    { label: '今日已完成', value: completed, hint: `今日完成率 ${rate}`, tone: 'green' },
    { label: '逾期未完成', value: value?.overdueCount ?? 0, hint: '含已逾期与待扫描到期任务', tone: 'orange' },
    { label: '待跟进异常', value: value?.pendingCaseCount ?? 0, hint: '待处理 + 跟进中', tone: 'red' }
  ]
})

const filteredQueue = computed<CaseQueueItem[]>(() => {
  const queue = data.value?.priorityQueue ?? []
  switch (filter.value) {
    case 'HIGH':
      return queue.filter((item) => item.priority === 'HIGH')
    case 'RULE':
      return queue.filter((item) => item.triggerSource === 'RULE')
    case 'OVERDUE':
      return queue.filter((item) => item.triggerSource === 'OVERDUE')
    case 'AI':
      return queue.filter((item) => item.aiReviewStatus === 'PENDING')
    default:
      return queue
  }
})

const lastUpdatedText = computed(() =>
  lastUpdated.value ? formatDateTime(lastUpdated.value) : '尚未刷新'
)

function aiState(row: CaseQueueItem) {
  return aiWorkbenchState(row.aiStatus, row.aiReviewStatus)
}

async function loadDashboard(silent: boolean) {
  if (refreshing.value) {
    return
  }
  refreshing.value = true
  if (!silent) {
    loading.value = true
  }
  try {
    data.value = await getDashboard()
    lastUpdated.value = new Date()
  } catch (error) {
    if (!silent) {
      ElMessage.error(errorMessage(error))
    }
  } finally {
    refreshing.value = false
    loading.value = false
  }
}

function openEpisode(episodeId: number) {
  router.push(`/episodes/${episodeId}`)
}

function openCase(caseId: number) {
  activeCaseId.value = caseId
  drawerVisible.value = true
}

function onVisibilityChange() {
  if (document.visibilityState === 'visible') {
    loadDashboard(true)
  }
}

onMounted(() => {
  loadDashboard(false)
  timer = window.setInterval(() => {
    if (document.visibilityState === 'visible') {
      loadDashboard(true)
    }
  }, 15000)
  document.addEventListener('visibilitychange', onVisibilityChange)
})

onBeforeUnmount(() => {
  if (timer) {
    window.clearInterval(timer)
  }
  document.removeEventListener('visibilitychange', onVisibilityChange)
})
</script>

<style scoped>
.eyebrow {
  margin: 0 0 5px;
  color: #3d76bb;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.12em;
}

.refresh-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  padding-top: 8px;
  white-space: nowrap;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 16px;
}

.stat-card {
  position: relative;
  overflow: hidden;
  border: 1px solid #e6edf6;
  border-radius: 12px;
}

.stat-card::before {
  position: absolute;
  top: 0;
  left: 0;
  width: 4px;
  height: 100%;
  background: #6c9be6;
  content: "";
}

.stat-card.green::before {
  background: #3caa7b;
}

.stat-card.orange::before {
  background: #e39a35;
}

.stat-card.red::before {
  background: #d75a5a;
}

.stat-label {
  color: #607089;
  font-size: 13px;
}

.stat-value {
  margin: 8px 0 5px;
  color: #152d4b;
  font-size: 34px;
  font-weight: 800;
  line-height: 1;
}

.stat-card.orange .stat-value {
  color: #b66a12;
}

.stat-card.red .stat-value {
  color: #b74444;
}

.stat-hint {
  color: #8a98a9;
  font-size: 12px;
}

.queue-card {
  border: 1px solid #e6edf6;
  border-radius: 12px;
}

.queue-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
}

.queue-header .section-title {
  margin-bottom: 4px;
}

.small-text {
  font-size: 12px;
}

.patient-no {
  margin-top: 2px;
  color: #8b98a9;
  font-size: 12px;
}

.queue-table {
  width: 100%;
}

@media (max-width: 1100px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .stat-grid {
    grid-template-columns: 1fr;
  }
}
</style>
