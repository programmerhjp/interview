<template>
  <main class="patient-page no-tabbar task-page">
    <van-nav-bar title="随访填写" left-text="返回" left-arrow @click-left="goBack" />

    <div v-if="loading" class="loading-wrap">
      <van-loading color="#2d7ad6" vertical>正在加载问卷…</van-loading>
    </div>

    <div v-else-if="!task" class="empty-wrap">
      <van-empty image="search" :description="emptyDescription">
        <div class="empty-actions">
          <van-button type="primary" round size="small" @click="goBack">返回今日待办</van-button>
          <van-button v-if="loadError" plain round size="small" @click="load">重新加载</van-button>
        </div>
      </van-empty>
    </div>

    <template v-else-if="submitted && result">
      <section class="success-section">
        <div class="success-icon">✓</div>
        <h1>提交成功，感谢配合！</h1>
        <p class="success-task">{{ task.title }}</p>

        <div v-if="result.needsFollowup" class="followup-card">
          系统已将您的重点反馈同步给责任护士，医护人员将尽快与您联系核实。
          如遇紧急胸痛或呼吸困难，请立即前往医院急诊。
        </div>

        <div class="success-actions">
          <van-button type="primary" block round @click="router.replace('/')">
            返回今日待办
          </van-button>
          <van-button plain block round @click="router.replace('/history')">
            查看历史记录
          </van-button>
        </div>
      </section>
      <ComplianceFooter />
    </template>

    <template v-else>
      <section class="task-title-card">
        <div class="task-tags">
          <van-tag :type="tagType(toneFor('taskType', task.taskType))" plain>
            {{ labelFor('taskType', task.taskType) }}
          </van-tag>
          <van-tag v-if="task.status === 'OVERDUE'" type="danger" effect="dark">
            已逾期
          </van-tag>
        </div>
        <h1>{{ task.title }}</h1>
        <p>截止时间：{{ formatDateTime(task.dueAt) }}</p>
      </section>

      <section class="form-section">
        <div v-for="field in fields" :key="field.key" class="question-card">
          <div class="question-label">
            {{ field.label }}
            <span v-if="field.required" class="required-mark">*</span>
          </div>

          <template v-if="field.type === 'number'">
            <van-field
              v-model="answers[field.key]"
              type="number"
              :border="false"
              :placeholder="numberPlaceholder(field)"
              clearable
              class="number-field"
              @update:model-value="clearError(field.key)"
            >
              <template #button>
                <span class="unit">{{ field.unit }}</span>
              </template>
            </van-field>
          </template>

          <template v-else-if="field.type === 'single_select'">
            <van-radio-group
              v-model="answers[field.key]"
              class="choice-stack"
              @change="clearError(field.key)"
            >
              <van-radio
                v-for="option in field.options || []"
                :key="option.value"
                :name="option.value"
              >
                {{ option.label }}
              </van-radio>
            </van-radio-group>
          </template>

          <template v-else-if="field.type === 'multi_select'">
            <van-checkbox-group
              v-model="answers[field.key]"
              class="choice-stack"
              @change="onMultiChange(field, $event)"
            >
              <van-checkbox
                v-for="option in field.options || []"
                :key="option.value"
                :name="option.value"
                shape="square"
              >
                {{ option.label }}
              </van-checkbox>
            </van-checkbox-group>
          </template>

          <div v-if="errors[field.key]" class="field-error">{{ errors[field.key] }}</div>
        </div>

        <div v-if="task.formSchema.allowFreeText" class="question-card">
          <div class="question-label">
            补充留言 <span class="optional-mark">选填</span>
          </div>
          <van-field
            v-model="freeText"
            type="textarea"
            :border="false"
            :maxlength="2000"
            show-word-limit
            autosize
            placeholder="如有其他不适或想告诉护士的话，可在此留言（选填）"
            class="free-text-field"
          />
          <div v-if="errors.freeText" class="field-error">{{ errors.freeText }}</div>
        </div>
      </section>

      <div class="submit-bar">
        <p>提交后将同步给责任护士，请核对后再提交。</p>
        <van-button
          type="primary"
          block
          round
          :loading="submitting"
          :disabled="submitting"
          @click="onSubmit"
        >
          提交
        </van-button>
      </div>
      <ComplianceFooter />
    </template>
  </main>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import {
  errorMessage,
  formatDateTime,
  getPatientToday,
  labelFor,
  newIdempotencyKey,
  submitTask,
  toneFor,
  type Answers,
  type FormField,
  type PatientTaskView,
  type SubmitResponse
} from '@followup/shared'
import ComplianceFooter from '../components/ComplianceFooter.vue'

const props = defineProps<{ taskId: string }>()
const router = useRouter()

const task = ref<PatientTaskView | null>(null)
const loading = ref(true)
const loadError = ref('')
const submitting = ref(false)
const submitted = ref(false)
const result = ref<SubmitResponse | null>(null)
const freeText = ref('')
const answers = reactive<Record<string, any>>({})
const errors = reactive<Record<string, string>>({})
const previousMulti = reactive<Record<string, string[]>>({})

const numericTaskId = Number(props.taskId)
const idempotencyKey = newIdempotencyKey(Number.isFinite(numericTaskId) ? numericTaskId : 'unknown')

const fields = computed<FormField[]>(() => task.value?.formSchema.fields ?? [])
const emptyDescription = computed(
  () => loadError.value || '任务已完成或不存在，请返回今日待办查看。'
)

function tagType(tone: ReturnType<typeof toneFor>) {
  return tone === 'info' ? 'default' : tone
}

function numberPlaceholder(field: FormField): string {
  if (field.min !== undefined && field.max !== undefined) {
    return `请输入 ${field.min}–${field.max}`
  }
  if (field.min !== undefined) {
    return `请输入（≥ ${field.min}）`
  }
  if (field.max !== undefined) {
    return `请输入（≤ ${field.max}）`
  }
  return '请输入数值'
}

function resetForm() {
  for (const key of Object.keys(answers)) {
    delete answers[key]
  }
  for (const key of Object.keys(errors)) {
    delete errors[key]
  }
  for (const key of Object.keys(previousMulti)) {
    delete previousMulti[key]
  }
  freeText.value = ''
  for (const field of fields.value) {
    if (field.type === 'multi_select') {
      answers[field.key] = []
      previousMulti[field.key] = []
    } else {
      answers[field.key] = ''
    }
  }
}

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    if (!Number.isFinite(numericTaskId) || numericTaskId <= 0) {
      task.value = null
      return
    }
    const list = await getPatientToday()
    const found = list.find((item) => item.id === numericTaskId)
    if (!found || !['PENDING', 'OVERDUE'].includes(found.status)) {
      task.value = null
      return
    }
    task.value = found
    resetForm()
  } catch (error) {
    task.value = null
    loadError.value = errorMessage(error)
    showToast(loadError.value)
  } finally {
    loading.value = false
  }
}

function clearError(key: string) {
  delete errors[key]
}

function onMultiChange(field: FormField, value: unknown) {
  const current = Array.isArray(value) ? [...value] : []
  const previous = previousMulti[field.key] ?? []
  let next = current

  if (current.includes('none') && current.length > 1) {
    next = previous.includes('none')
      ? current.filter((item) => item !== 'none')
      : ['none']
  }

  answers[field.key] = next
  previousMulti[field.key] = next
  clearError(field.key)
}

function validate(): boolean {
  const nextErrors: Record<string, string> = {}

  for (const field of fields.value) {
    const value = answers[field.key]

    if (field.type === 'number') {
      const raw = value === null || value === undefined ? '' : String(value).trim()
      if (!raw) {
        if (field.required) {
          nextErrors[field.key] = `请填写${field.label}`
        }
        continue
      }
      const number = Number(raw)
      if (!Number.isFinite(number)) {
        nextErrors[field.key] = '请输入有效数值'
      } else if (field.min !== undefined && number < field.min) {
        nextErrors[field.key] = `不能小于 ${field.min}`
      } else if (field.max !== undefined && number > field.max) {
        nextErrors[field.key] = `不能大于 ${field.max}`
      }
      continue
    }

    if (field.type === 'single_select') {
      if (field.required && !value) {
        nextErrors[field.key] = '请选择一项'
      }
      continue
    }

    if (field.type === 'multi_select') {
      const selected = Array.isArray(value) ? value : []
      if (field.required && selected.length === 0) {
        nextErrors[field.key] = '请至少选择一项'
      } else if (selected.includes('none') && selected.length > 1) {
        nextErrors[field.key] = '“无明显不适”不能与其他症状同时选择'
      }
    }
  }

  if (freeText.value.length > 2000) {
    nextErrors.freeText = '留言内容不能超过 2000 字'
  }

  for (const key of Object.keys(errors)) {
    delete errors[key]
  }
  Object.assign(errors, nextErrors)

  if (Object.keys(nextErrors).length) {
    showToast('请检查表单填写')
    window.setTimeout(() => {
      document.querySelector('.field-error')?.scrollIntoView({ behavior: 'smooth', block: 'center' })
    }, 50)
    return false
  }
  return true
}

function buildPayload(): Answers {
  const payload: Answers = {}
  for (const field of fields.value) {
    const value = answers[field.key]
    if (field.type === 'number') {
      const raw = value === null || value === undefined ? '' : String(value).trim()
      if (raw) {
        payload[field.key] = Number(raw)
      }
    } else if (field.type === 'multi_select') {
      payload[field.key] = Array.isArray(value) ? value : []
    } else if (value !== undefined && value !== null) {
      payload[field.key] = value
    }
  }
  return payload
}

async function onSubmit() {
  if (!task.value || submitting.value || !validate()) {
    return
  }

  submitting.value = true
  try {
    const response = await submitTask(task.value.id, {
      idempotencyKey,
      answers: buildPayload(),
      freeText: freeText.value.trim() || null
    })
    result.value = response
    submitted.value = true
    window.scrollTo({ top: 0, behavior: 'smooth' })
  } catch (error) {
    showToast(errorMessage(error))
  } finally {
    submitting.value = false
  }
}

function goBack() {
  router.replace('/')
}

onMounted(load)
</script>

<style scoped>
.task-page {
  padding-top: 0;
}

.task-page :deep(.van-nav-bar) {
  margin: 0 -14px 14px;
  background: transparent;
}

.loading-wrap {
  display: grid;
  place-items: center;
  min-height: 300px;
}

.empty-wrap {
  padding-top: 34px;
}

.empty-actions {
  display: flex;
  flex-direction: column;
  gap: 10px;
  align-items: center;
}

.task-title-card {
  padding: 15px 16px 16px;
  border: 1px solid #e4ecf6;
  border-radius: 15px;
  background: linear-gradient(180deg, #ffffff 0%, #f8fbff 100%);
}

.task-tags {
  display: flex;
  gap: 6px;
  margin-bottom: 10px;
}

.task-title-card h1 {
  margin: 0 0 9px;
  color: #1c385b;
  font-size: 20px;
  line-height: 1.5;
}

.task-title-card p {
  margin: 0;
  color: #8492a4;
  font-size: 12px;
}

.form-section {
  margin-top: 14px;
}

.question-card {
  margin-bottom: 12px;
  padding: 15px 15px 13px;
  border: 1px solid #e8eef6;
  border-radius: 14px;
  background: #fff;
  box-shadow: 0 4px 12px rgba(36, 65, 102, 0.035);
}

.question-label {
  margin-bottom: 10px;
  color: #273d59;
  font-size: 15px;
  font-weight: 650;
  line-height: 1.55;
}

.required-mark {
  color: #d74d4d;
}

.optional-mark {
  margin-left: 5px;
  color: #98a5b6;
  font-size: 12px;
  font-weight: 400;
}

.number-field {
  padding: 0;
  border-radius: 8px;
  background: #f7faff;
}

.number-field :deep(.van-field__control) {
  min-height: 44px;
  color: #203a5b;
  font-size: 17px;
}

.unit {
  color: #6f8199;
  font-size: 14px;
}

.choice-stack {
  display: flex;
  flex-direction: column;
  gap: 13px;
  padding: 2px 0;
}

.free-text-field {
  padding: 0;
  background: #f7faff;
  border-radius: 8px;
}

.free-text-field :deep(.van-field__control) {
  line-height: 1.75;
}

.field-error {
  margin-top: 8px;
  color: #d34d4d;
  font-size: 12px;
  line-height: 1.5;
}

.submit-bar {
  padding: 6px 2px 2px;
}

.submit-bar p {
  margin: 0 0 10px;
  color: #8796a9;
  font-size: 12px;
  line-height: 1.6;
  text-align: center;
}

.success-section {
  padding: 26px 10px 12px;
  text-align: center;
}

.success-icon {
  display: grid;
  place-items: center;
  width: 68px;
  height: 68px;
  margin: 10px auto 18px;
  border-radius: 50%;
  background: #eaf8f0;
  color: #2fa16f;
  font-size: 38px;
  font-weight: 700;
}

.success-section h1 {
  margin: 0 0 8px;
  color: #1e3d5e;
  font-size: 23px;
}

.success-task {
  margin: 0 0 18px;
  color: #8997a8;
  font-size: 13px;
  line-height: 1.6;
}

.followup-card {
  margin: 0 0 18px;
  padding: 14px 15px;
  border: 1px solid #cfe2f7;
  border-radius: 12px;
  background: #f1f8ff;
  color: #365b81;
  font-size: 13px;
  line-height: 1.85;
  text-align: left;
}

.success-actions {
  display: flex;
  flex-direction: column;
  gap: 11px;
  padding: 0 8px;
}
</style>
