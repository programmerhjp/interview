<template>
  <section class="page-container">
    <div class="detail-toolbar">
      <el-button link type="primary" @click="goBack">← 返回患者列表</el-button>
      <el-button v-if="detail" type="primary" @click="planVisible = true">新建随访计划</el-button>
    </div>

    <div v-if="loading" v-loading="true" class="loading-box"></div>

    <el-result
      v-else-if="error"
      icon="warning"
      :title="errorTitle"
      :sub-title="error"
    >
      <template #extra>
        <el-button type="primary" @click="goBack">返回患者列表</el-button>
      </template>
    </el-result>

    <template v-else-if="detail">
      <el-card class="info-card" shadow="never">
        <div class="patient-heading">
          <div>
            <h1>{{ detail.patient.name }}</h1>
            <span class="patient-no">{{ detail.patient.patientNo }}</span>
          </div>
          <el-tag :type="toneFor('episodeStatus', detail.episode.status)" effect="plain">
            {{ labelFor('episodeStatus', detail.episode.status) }}
          </el-tag>
        </div>

        <el-descriptions :column="4" border size="small" class="patient-info">
          <el-descriptions-item label="性别">
            {{ labelFor('gender', detail.patient.gender, '-') }}
          </el-descriptions-item>
          <el-descriptions-item label="出生日期">
            {{ formatDate(detail.patient.birthDate) }}
          </el-descriptions-item>
          <el-descriptions-item label="手机号">
            {{ detail.patient.phoneMasked }}
          </el-descriptions-item>
          <el-descriptions-item label="出院科室">
            {{ detail.episode.deptName }}
          </el-descriptions-item>
          <el-descriptions-item label="出院标签">
            {{ detail.episode.diagnosisTag || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="出院日期">
            {{ formatDate(detail.episode.dischargeDate) }}
          </el-descriptions-item>
          <el-descriptions-item label="就诊编号">
            {{ detail.episode.episodeNo || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="随访计划">
            {{ detail.plans.length }} 个
          </el-descriptions-item>
        </el-descriptions>
      </el-card>

      <el-tabs v-model="activeTab" class="detail-tabs">
        <el-tab-pane label="随访任务" name="tasks">
          <el-empty v-if="detail.tasks.length === 0" description="暂无随访任务" />
          <div v-else class="task-list">
            <el-card
              v-for="task in detail.tasks"
              :key="task.id"
              shadow="never"
              class="task-card"
            >
              <div class="task-head">
                <div class="task-title-wrap">
                  <span class="task-title">{{ task.title }}</span>
                  <el-tag :type="toneFor('taskType', task.taskType)" effect="plain" size="small">
                    {{ labelFor('taskType', task.taskType) }}
                  </el-tag>
                </div>
                <el-tag :type="toneFor('taskStatus', task.status)" effect="plain" size="small">
                  {{ labelFor('taskStatus', task.status) }}
                </el-tag>
              </div>
              <div class="task-meta">
                <span>节点 {{ task.nodeCode }}</span>
                <span>截止 {{ formatDateTime(task.dueAt) }}</span>
                <span v-if="task.completedAt">完成于 {{ formatDateTime(task.completedAt) }}</span>
              </div>

              <el-collapse v-if="task.submission" class="answer-collapse">
                <el-collapse-item title="查看答卷与规则命中" :name="String(task.id)">
                  <div v-if="task.submission.ruleHits.length" class="rule-list">
                    <el-alert
                      v-for="hit in task.submission.ruleHits"
                      :key="hit.ruleCode"
                      type="error"
                      :closable="false"
                      show-icon
                      :title="hit.reason"
                    />
                  </div>
                  <el-descriptions
                    v-if="answerItems(task).length"
                    :column="2"
                    border
                    size="small"
                    class="answer-grid"
                  >
                    <el-descriptions-item
                      v-for="item in answerItems(task)"
                      :key="item.key"
                      :label="item.label"
                    >
                      {{ item.value }}
                    </el-descriptions-item>
                  </el-descriptions>
                  <div v-if="task.submission.freeText" class="free-text-block">
                    <div class="free-text-label">患者留言</div>
                    <p>{{ task.submission.freeText }}</p>
                  </div>
                </el-collapse-item>
              </el-collapse>
              <div v-else class="muted no-answer">
                {{ task.status === 'OVERDUE' ? '患者尚未提交该任务' : '尚未提交' }}
              </div>
            </el-card>
          </div>
        </el-tab-pane>

        <el-tab-pane label="异常与处置" name="cases">
          <el-card shadow="never" class="table-card">
            <el-table :data="detail.cases" row-key="id" stripe empty-text="暂无异常事项">
              <el-table-column label="优先级" width="82">
                <template #default="{ row }">
                  <el-tag :type="toneFor('priority', row.priority)" effect="dark" size="small">
                    {{ labelFor('priority', row.priority) }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="来源" width="104">
                <template #default="{ row }">
                  <el-tag :type="toneFor('triggerSource', row.triggerSource)" effect="plain" size="small">
                    {{ labelFor('triggerSource', row.triggerSource) }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="title" label="事项" min-width="200" show-overflow-tooltip />
              <el-table-column label="状态" width="90">
                <template #default="{ row }">
                  <el-tag :type="toneFor('caseStatus', row.status)" effect="plain" size="small">
                    {{ labelFor('caseStatus', row.status) }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="AI 审核" width="112">
                <template #default="{ row }">
                  {{ labelFor('aiReviewStatus', row.aiReviewStatus) }}
                </template>
              </el-table-column>
              <el-table-column label="处置记录" width="88" align="center">
                <template #default="{ row }">{{ row.handlingRecords?.length ?? 0 }}</template>
              </el-table-column>
              <el-table-column label="产生时间" width="144">
                <template #default="{ row }">{{ formatDateTime(row.openedAt) }}</template>
              </el-table-column>
              <el-table-column label="操作" width="92" fixed="right">
                <template #default="{ row }">
                  <el-button link type="primary" @click="openCase(row.id)">
                    {{ row.status === 'RESOLVED' ? '查看' : '处理' }}
                  </el-button>
                </template>
              </el-table-column>
            </el-table>
          </el-card>
        </el-tab-pane>

        <el-tab-pane label="生命体征" name="observations">
          <el-card shadow="never" class="table-card">
            <el-table :data="detail.observations" row-key="id" stripe empty-text="暂无生命体征记录">
              <el-table-column label="上报时间" width="160">
                <template #default="{ row }">{{ formatDateTime(row.measuredAt) }}</template>
              </el-table-column>
              <el-table-column label="指标" width="150">
                <template #default="{ row }">{{ labelFor('metric', row.metricCode) }}</template>
              </el-table-column>
              <el-table-column label="数值" width="130">
                <template #default="{ row }">
                  <span :class="{ 'critical-value': isCritical(row) }">{{ row.valueNum }}</span>
                </template>
              </el-table-column>
              <el-table-column prop="unit" label="单位" />
            </el-table>
            <div class="table-note">体温高于或等于 38℃、疼痛评分高于或等于 7 分时会标红提示。</div>
          </el-card>
        </el-tab-pane>

        <el-tab-pane label="随访计划" name="plans">
          <el-card shadow="never" class="table-card">
            <el-table :data="detail.plans" row-key="id" stripe empty-text="暂无随访计划">
              <el-table-column prop="name" label="计划名称" min-width="190" />
              <el-table-column label="模板版本" width="100" align="center">
                <template #default="{ row }">v{{ row.templateVersion }}</template>
              </el-table-column>
              <el-table-column label="开始日期" width="118">
                <template #default="{ row }">{{ formatDate(row.startDate) }}</template>
              </el-table-column>
              <el-table-column label="结束日期" width="118">
                <template #default="{ row }">{{ formatDate(row.endDate) }}</template>
              </el-table-column>
              <el-table-column label="状态" width="100">
                <template #default="{ row }">
                  <el-tag :type="toneFor('planStatus', row.status)" effect="plain" size="small">
                    {{ labelFor('planStatus', row.status) }}
                  </el-tag>
                </template>
              </el-table-column>
            </el-table>
          </el-card>
        </el-tab-pane>
      </el-tabs>

      <CreatePlanDialog
        v-model="planVisible"
        :episode-id="Number(episodeId)"
        @created="load"
      />
      <CaseDetailDrawer
        v-model="caseDrawerVisible"
        :case-id="activeCaseId"
        @changed="load"
      />
    </template>
  </section>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  ApiError,
  buildAnswerItems,
  errorMessage,
  formatDate,
  formatDateTime,
  getEpisodeDetail,
  labelFor,
  toneFor,
  type EpisodeDetailResponse,
  type FollowupTaskDetail,
  type PatientObservation
} from '@followup/shared'
import CreatePlanDialog from '../components/CreatePlanDialog.vue'
import CaseDetailDrawer from '../components/CaseDetailDrawer.vue'

const props = defineProps<{ episodeId: string }>()
const router = useRouter()

const detail = ref<EpisodeDetailResponse | null>(null)
const loading = ref(false)
const error = ref('')
const errorStatus = ref(0)
const activeTab = ref('tasks')
const planVisible = ref(false)
const caseDrawerVisible = ref(false)
const activeCaseId = ref<number | null>(null)

const errorTitle = computed(() => {
  if (errorStatus.value === 403) {
    return '无权访问该患者档案'
  }
  if (errorStatus.value === 404) {
    return '患者档案不存在'
  }
  return '患者档案加载失败'
})

async function load() {
  const episodeId = Number(props.episodeId)
  if (!Number.isFinite(episodeId) || episodeId <= 0) {
    detail.value = null
    error.value = '就诊周期编号无效'
    errorStatus.value = 400
    return
  }

  loading.value = true
  error.value = ''
  errorStatus.value = 0
  try {
    detail.value = await getEpisodeDetail(episodeId)
  } catch (requestError) {
    detail.value = null
    error.value = errorMessage(requestError)
    errorStatus.value = requestError instanceof ApiError ? requestError.status : 0
    ElMessage.error(error.value)
  } finally {
    loading.value = false
  }
}

watch(
  () => props.episodeId,
  () => load(),
  { immediate: true }
)

function goBack() {
  router.push('/episodes')
}

function answerItems(task: FollowupTaskDetail) {
  return buildAnswerItems(task.formSchema, task.submission?.answers)
}

function isCritical(observation: PatientObservation): boolean {
  const value = Number(observation.valueNum)
  if (observation.metricCode === 'TEMP') {
    return value >= 38
  }
  if (observation.metricCode === 'PAIN_SCORE') {
    return value >= 7
  }
  return false
}

function openCase(caseId: number) {
  activeCaseId.value = caseId
  caseDrawerVisible.value = true
}
</script>

<style scoped>
.detail-toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}

.loading-box {
  height: 360px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.7);
}

.info-card {
  border: 1px solid #e5edf7;
  border-radius: 12px;
}

.patient-heading {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 14px;
  margin-bottom: 14px;
}

.patient-heading h1 {
  display: inline-block;
  margin: 0 10px 0 0;
  color: #193452;
  font-size: 24px;
}

.patient-no {
  color: #7b8da4;
  font-size: 13px;
}

.detail-tabs {
  margin-top: 12px;
  padding: 0 16px 16px;
  border: 1px solid #e5edf7;
  border-radius: 12px;
  background: #fff;
}

.task-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.task-card {
  border: 1px solid #e7eef7;
  border-radius: 10px;
}

.task-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
}

.task-title-wrap {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.task-title {
  color: #203b5b;
  font-size: 15px;
  font-weight: 700;
}

.task-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 7px;
  color: #7e8fa4;
  font-size: 12px;
}

.answer-collapse {
  margin-top: 10px;
}

.rule-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin-bottom: 10px;
}

.answer-grid {
  margin-bottom: 10px;
}

.free-text-block {
  padding: 10px 12px;
  border: 1px solid #e7eef7;
  border-radius: 8px;
  background: #fbfdff;
}

.free-text-label {
  margin-bottom: 5px;
  color: #6d7f96;
  font-size: 12px;
  font-weight: 700;
}

.free-text-block p {
  margin: 0;
  color: #3d5068;
  line-height: 1.8;
  white-space: pre-wrap;
}

.no-answer {
  margin-top: 10px;
  padding: 10px 12px;
  border-radius: 7px;
  background: #f7f9fc;
  font-size: 13px;
}

.table-card {
  border: 0;
  box-shadow: none;
}

.critical-value {
  color: #c94444;
  font-weight: 800;
}

.table-note {
  margin-top: 10px;
  color: #8a98aa;
  font-size: 12px;
}
</style>
