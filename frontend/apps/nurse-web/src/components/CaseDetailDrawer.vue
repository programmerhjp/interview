<template>
  <el-drawer
    v-model="visible"
    :size="drawerSize"
    title="异常事项处理"
    destroy-on-close
  >
    <div v-loading="loading" class="drawer-body">
      <el-alert
        v-if="error"
        type="warning"
        :closable="false"
        show-icon
        :title="error"
        description="请确认该事项仍存在并且当前账号有权限访问。"
      />

      <template v-if="detail">
        <div class="patient-strip">
          <div class="patient-main">
            <span class="patient-name">{{ detail.patient?.name || '未知患者' }}</span>
            <span class="muted">{{ detail.patient?.patientNo || '-' }}</span>
            <span class="muted">{{ detail.patient?.phoneMasked || '-' }}</span>
          </div>
          <div class="episode-main">
            <span>{{ detail.episode.deptName }} · {{ detail.episode.diagnosisTag || '未填写诊断标签' }}</span>
            <span class="muted">出院日期 {{ formatDate(detail.episode.dischargeDate) }}</span>
            <el-link type="primary" underline="never" @click="goEpisode">
              查看完整档案
            </el-link>
          </div>
        </div>

        <div class="case-title-row">
          <div>
            <div class="case-title">{{ detail.case.title }}</div>
            <div class="case-meta">
              <el-tag :type="toneFor('priority', detail.case.priority)" effect="dark" size="small">
                {{ labelFor('priority', detail.case.priority) }}
              </el-tag>
              <el-tag :type="toneFor('triggerSource', detail.case.triggerSource)" effect="plain" size="small">
                {{ labelFor('triggerSource', detail.case.triggerSource) }}
              </el-tag>
              <el-tag :type="toneFor('caseStatus', detail.case.status)" effect="plain" size="small">
                {{ labelFor('caseStatus', detail.case.status) }}
              </el-tag>
            </div>
          </div>
          <span class="muted">产生于 {{ formatDateTime(detail.case.openedAt) }}</span>
        </div>

        <section class="detail-section">
          <h3 class="section-label">患者原始反馈与规则判定</h3>

          <template v-if="submission">
            <div v-if="submission.ruleHits.length" class="rule-hits">
              <el-alert
                v-for="hit in submission.ruleHits"
                :key="hit.ruleCode"
                type="error"
                effect="light"
                :closable="false"
                show-icon
                :title="hit.reason"
              />
            </div>
            <div v-else class="muted no-rule">本次提交未命中确定性规则红线。</div>

            <el-descriptions :column="2" border size="small" class="answer-grid">
              <el-descriptions-item
                v-for="item in answerItems"
                :key="item.key"
                :label="item.label"
              >
                {{ item.value }}
              </el-descriptions-item>
            </el-descriptions>

            <div class="free-text-card">
              <div class="free-text-label">患者留言原文</div>
              <p v-if="submission.freeText" class="free-text">
                <template v-for="(segment, index) in highlightedText" :key="index">
                  <mark v-if="segment.highlighted" class="evidence-highlight">{{ segment.text }}</mark>
                  <span v-else>{{ segment.text }}</span>
                </template>
              </p>
              <p v-else class="muted">患者未填写留言。</p>
            </div>
          </template>

          <el-alert
            v-else-if="detail.case.triggerSource === 'OVERDUE'"
            type="warning"
            :closable="false"
            show-icon
            :title="`患者尚未提交该任务（${detail.task?.title || '随访任务'} · ${labelFor('taskStatus', detail.task?.status)}）`"
          />
          <div v-else class="muted">暂无答卷内容。</div>
        </section>

        <section class="detail-section">
          <h3 class="section-label">AI 辅助建议与人工确认</h3>

          <template v-if="aiResult">
            <div class="ai-card">
              <div class="ai-card-head">
                <span class="ai-card-title">AI 建议快照</span>
                <div class="ai-tags">
                  <el-tag :type="toneFor('priority', aiResult.priority)" effect="plain" size="small">
                    建议优先级：{{ labelFor('priority', aiResult.priority) }}
                  </el-tag>
                  <el-tag :type="toneFor('suggestedAction', aiResult.suggested_action)" effect="plain" size="small">
                    {{ labelFor('suggestedAction', aiResult.suggested_action, '未给出流程建议') }}
                  </el-tag>
                </div>
              </div>
              <p class="ai-summary">{{ aiResult.summary || '暂无摘要文本' }}</p>
              <div v-if="evidenceQuotes.length" class="evidence-list">
                <div class="evidence-title">原文依据</div>
                <ul>
                  <li v-for="(quote, index) in evidenceQuotes" :key="index">{{ quote }}</li>
                </ul>
              </div>
            </div>

            <div v-if="detail.case.aiReviewStatus === 'PENDING'" class="review-actions">
              <el-button
                type="success"
                :loading="reviewing"
                @click="onConfirmAi"
              >
                确认 AI 建议
              </el-button>
              <el-button type="danger" plain :loading="reviewing" @click="openRejectDialog">
                驳回建议
              </el-button>
            </div>
            <div v-else class="review-result">
              <el-tag :type="toneFor('aiReviewStatus', detail.case.aiReviewStatus)" effect="light">
                {{ labelFor('aiReviewStatus', detail.case.aiReviewStatus) }}
              </el-tag>
              <span v-if="detail.case.aiReviewStatus === 'REJECTED'" class="muted">
                驳回原因：{{ labelFor('aiRejectReason', detail.case.aiRejectReason) }}
              </span>
            </div>
            <p class="review-note">
              确认或驳回 AI 建议仅记录研判意见，不会自动关闭事项，请在下方记录人工处置。
            </p>
          </template>

          <el-alert
            v-else-if="submission?.aiStatus === 'PENDING'"
            type="info"
            :closable="false"
            show-icon
            title="AI 正在后台整理患者留言，请稍候自动刷新（当前可直接依据规则与原文处置）"
          />
          <el-alert
            v-else-if="submission?.aiStatus === 'FAILED'"
            type="warning"
            :closable="false"
            show-icon
            title="AI 摘要暂时不可用，已自动回退为规则判定与患者原文"
          />
          <div v-else class="muted ai-empty">
            当前事项未触发 AI 整理，由确定性规则/逾期机制生成。
          </div>
        </section>

        <section class="detail-section">
          <h3 class="section-label">历史处置时间线</h3>
          <el-timeline v-if="detail.handlingRecords.length">
            <el-timeline-item
              v-for="record in detail.handlingRecords"
              :key="record.id"
              :timestamp="formatDateTime(record.createdAt)"
              placement="top"
            >
              <div class="timeline-head">
                <el-tag :type="toneFor('handlingAction', record.action)" effect="plain" size="small">
                  {{ labelFor('handlingAction', record.action) }}
                </el-tag>
                <el-tag v-if="record.resultNote.includes('【系统自动关闭】')" type="info" size="small">
                  系统自动
                </el-tag>
              </div>
              <p class="record-note">{{ record.resultNote }}</p>
              <div v-if="record.nextFollowUpAt" class="muted record-next">
                下次跟进时间：{{ formatDateTime(record.nextFollowUpAt) }}
              </div>
            </el-timeline-item>
          </el-timeline>
          <el-empty v-else description="暂无处置记录" :image-size="48" />
        </section>

        <section class="detail-section handling-section">
          <h3 class="section-label">人工处置</h3>

          <el-alert
            v-if="detail.case.status === 'RESOLVED'"
            type="success"
            :closable="false"
            show-icon
            :title="`该事项已于 ${formatDateTime(detail.case.closedAt)} 结案关闭`"
          />

          <template v-else>
            <el-form label-position="top" @submit.prevent>
              <el-form-item label="处置动作">
                <el-radio-group v-model="handleForm.action">
                  <el-radio value="CONTACTED">已联系</el-radio>
                  <el-radio value="NO_ANSWER">未接通</el-radio>
                  <el-radio value="RESCHEDULED">已改期</el-radio>
                  <el-radio value="CLOSED">结案关闭</el-radio>
                </el-radio-group>
              </el-form-item>

              <el-form-item v-if="handleForm.action === 'RESCHEDULED'" label="下次跟进时间">
                <el-date-picker
                  v-model="handleForm.nextFollowUpAt"
                  type="datetime"
                  placeholder="必须晚于当前时间"
                  :disabled-date="disablePastDate"
                  style="width: 100%"
                />
              </el-form-item>

              <el-form-item label="处置说明">
                <el-input
                  v-model="handleForm.resultNote"
                  type="textarea"
                  :rows="3"
                  placeholder="请填写与患者沟通或处理的结果"
                />
                <div class="quick-notes">
                  <el-button
                    v-for="note in quickNotes"
                    :key="note"
                    size="small"
                    plain
                    @click="handleForm.resultNote = note"
                  >
                    {{ note }}
                  </el-button>
                </div>
              </el-form-item>
              <el-button type="primary" :loading="handling" @click="onSubmitHandle">
                提交处置
              </el-button>
            </el-form>
          </template>
        </section>
      </template>
    </div>

    <el-dialog v-model="rejectDialogVisible" title="驳回 AI 建议" width="430px" append-to-body>
      <p class="reject-hint">请选择驳回原因，便于后续回溯 AI 建议的质量。</p>
      <el-radio-group v-model="rejectReason" class="reject-options">
        <el-radio v-for="option in rejectOptions" :key="option.value" :value="option.value">
          {{ option.label }}
        </el-radio>
      </el-radio-group>
      <template #footer>
        <el-button @click="rejectDialogVisible = false">取消</el-button>
        <el-button type="danger" :loading="reviewing" @click="onSubmitReject">确认驳回</el-button>
      </template>
    </el-dialog>
  </el-drawer>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  buildAnswerItems,
  errorMessage,
  evidenceQuotes as extractEvidenceQuotes,
  formatDate,
  formatDateTime,
  getCaseDetail,
  handleCase,
  labelFor,
  reviewAi,
  shanghaiDateKey,
  splitHighlightedText,
  toIsoOrNull,
  todayShanghai,
  toneFor,
  type CaseDetailResponse,
  type ReviewAiRequest
} from '@followup/shared'

const props = defineProps<{
  modelValue: boolean
  caseId: number | null
}>()

const emit = defineEmits<{
  (event: 'update:modelValue', value: boolean): void
  (event: 'changed'): void
}>()

const router = useRouter()

const drawerSize = window.innerWidth <= 900 ? '96vw' : '820px'
const visible = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value)
})

const detail = ref<CaseDetailResponse | null>(null)
const loading = ref(false)
const error = ref('')
const reviewing = ref(false)
const handling = ref(false)
const rejectDialogVisible = ref(false)
const rejectReason = ref('')

const handleForm = reactive<{
  action: string
  resultNote: string
  nextFollowUpAt: Date | string | null
}>({
  action: 'CONTACTED',
  resultNote: '',
  nextFollowUpAt: null
})

const quickNotes = [
  '已电话联系患者，核对症状并完成健康宣教。',
  '电话未接通，已发送站内提醒，计划再次联系。',
  '本次反馈已核实，风险已处理并结案。'
]

const rejectOptions = [
  'FALSE_POSITIVE',
  'MISSED_SYMPTOM',
  'INACCURATE_SUMMARY',
  'IRRELEVANT_EVIDENCE'
].map((value) => ({ value, label: labelFor('aiRejectReason', value) }))

const submission = computed(() => detail.value?.submission ?? null)
const aiResult = computed(() => detail.value?.case.aiResult ?? null)
const evidenceQuotes = computed(() => extractEvidenceQuotes(aiResult.value))
const answerItems = computed(() =>
  buildAnswerItems(detail.value?.task?.formSchema, submission.value?.answers)
)
const highlightedText = computed(() =>
  splitHighlightedText(submission.value?.freeText, evidenceQuotes.value)
)

function resetHandlingForm() {
  handleForm.action = 'CONTACTED'
  handleForm.resultNote = ''
  handleForm.nextFollowUpAt = null
  rejectReason.value = ''
  rejectDialogVisible.value = false
}

async function loadDetail() {
  if (!props.caseId) {
    return
  }
  loading.value = true
  error.value = ''
  try {
    detail.value = await getCaseDetail(props.caseId)
  } catch (requestError) {
    detail.value = null
    error.value = errorMessage(requestError)
    ElMessage.error(error.value)
  } finally {
    loading.value = false
  }
}

watch(
  () => [props.modelValue, props.caseId] as const,
  ([open, caseId]) => {
    if (open && caseId) {
      resetHandlingForm()
      loadDetail()
    }
  },
  { immediate: true }
)

function goEpisode() {
  if (!detail.value) {
    return
  }
  visible.value = false
  router.push(`/episodes/${detail.value.episode.id}`)
}

async function onConfirmAi() {
  if (!props.caseId) {
    return
  }
  reviewing.value = true
  try {
    await reviewAi(props.caseId, { decision: 'CONFIRMED' })
    ElMessage.success('已确认 AI 建议')
    await loadDetail()
    emit('changed')
  } catch (requestError) {
    ElMessage.error(errorMessage(requestError))
  } finally {
    reviewing.value = false
  }
}

function openRejectDialog() {
  rejectReason.value = ''
  rejectDialogVisible.value = true
}

async function onSubmitReject() {
  if (!props.caseId) {
    return
  }
  if (!rejectReason.value) {
    ElMessage.warning('请选择驳回原因')
    return
  }
  reviewing.value = true
  try {
    const body: ReviewAiRequest = {
      decision: 'REJECTED',
      rejectReason: rejectReason.value
    }
    await reviewAi(props.caseId, body)
    ElMessage.success('已驳回 AI 建议')
    rejectDialogVisible.value = false
    await loadDetail()
    emit('changed')
  } catch (requestError) {
    ElMessage.error(errorMessage(requestError))
  } finally {
    reviewing.value = false
  }
}

function disablePastDate(date: Date): boolean {
  return shanghaiDateKey(date) < todayShanghai()
}

async function onSubmitHandle() {
  if (!props.caseId) {
    return
  }
  if (!handleForm.action) {
    ElMessage.warning('请选择处置动作')
    return
  }
  if (!handleForm.resultNote.trim()) {
    ElMessage.warning('请填写处置说明')
    return
  }

  let nextFollowUpAt: string | null = null
  if (handleForm.action === 'RESCHEDULED') {
    nextFollowUpAt = toIsoOrNull(handleForm.nextFollowUpAt)
    if (!nextFollowUpAt) {
      ElMessage.warning('请选择下次跟进时间')
      return
    }
    if (new Date(nextFollowUpAt).getTime() <= Date.now()) {
      ElMessage.warning('下次跟进时间必须晚于当前时间')
      return
    }
  }

  handling.value = true
  try {
    await handleCase(props.caseId, {
      action: handleForm.action,
      resultNote: handleForm.resultNote.trim(),
      nextFollowUpAt
    })
    ElMessage.success('处置已保存')
    await loadDetail()
    emit('changed')
  } catch (requestError) {
    ElMessage.error(errorMessage(requestError))
  } finally {
    handling.value = false
  }
}
</script>

<style scoped>
.drawer-body {
  min-height: 160px;
  color: #22344e;
}

.patient-strip {
  padding: 14px 16px;
  border: 1px solid #e2ebf6;
  border-radius: 10px;
  background: #f6faff;
}

.patient-main {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 10px;
}

.patient-name {
  color: #17365d;
  font-size: 20px;
  font-weight: 800;
}

.episode-main {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin-top: 8px;
  color: #58708d;
  font-size: 13px;
}

.case-title-row {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 14px;
  padding: 18px 2px 4px;
}

.case-title {
  margin-bottom: 8px;
  color: #1b304b;
  font-size: 17px;
  font-weight: 700;
  line-height: 1.5;
}

.case-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
}

.detail-section {
  margin-top: 18px;
  padding-top: 18px;
  border-top: 1px solid #e9eff7;
}

.section-label {
  margin: 0 0 12px;
  color: #263f60;
  font-size: 15px;
  font-weight: 800;
}

.rule-hits {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-bottom: 12px;
}

.no-rule {
  margin-bottom: 12px;
  font-size: 13px;
}

.answer-grid {
  margin-bottom: 12px;
}

.free-text-card {
  padding: 13px 14px;
  border: 1px solid #e7eef7;
  border-radius: 9px;
  background: #fbfdff;
}

.free-text-label {
  margin-bottom: 7px;
  color: #667a94;
  font-size: 12px;
  font-weight: 700;
}

.free-text {
  margin: 0;
  color: #31465f;
  line-height: 1.8;
  white-space: pre-wrap;
}

.evidence-highlight {
  padding: 1px 2px;
  border-radius: 3px;
  background: #fff0b8;
  color: inherit;
}

.ai-card {
  padding: 14px 16px;
  border: 1px solid #d8e6f8;
  border-radius: 10px;
  background: linear-gradient(135deg, #f7fbff 0%, #f1f7ff 100%);
}

.ai-card-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  flex-wrap: wrap;
  gap: 8px;
}

.ai-card-title {
  color: #2a568d;
  font-weight: 700;
}

.ai-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.ai-summary {
  margin: 12px 0 0;
  color: #31465f;
  line-height: 1.8;
}

.evidence-list {
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px dashed #cfe0f4;
}

.evidence-title {
  margin-bottom: 5px;
  color: #607997;
  font-size: 12px;
  font-weight: 700;
}

.evidence-list ul {
  margin: 0;
  padding-left: 18px;
  color: #516a86;
  line-height: 1.8;
}

.review-actions {
  display: flex;
  gap: 8px;
  margin-top: 12px;
}

.review-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}

.review-result {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 12px;
}

.review-note {
  margin: 10px 0 0;
  color: #8695a8;
  font-size: 12px;
  line-height: 1.7;
}

.ai-empty {
  padding: 2px 0;
  font-size: 13px;
}

.timeline-head {
  display: flex;
  gap: 6px;
  align-items: center;
}

.record-note {
  margin: 7px 0 0;
  color: #3b4f68;
  line-height: 1.75;
  white-space: pre-wrap;
}

.record-next {
  margin-top: 5px;
  font-size: 12px;
}

.handling-section {
  padding-bottom: 10px;
}

.quick-notes {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 8px;
}

.quick-notes :deep(.el-button + .el-button) {
  margin-left: 0;
}

.reject-hint {
  margin: 0 0 12px;
  color: #66758a;
  line-height: 1.7;
}

.reject-options {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 6px;
}

@media (max-width: 700px) {
  .case-title-row {
    flex-direction: column;
  }
}
</style>
