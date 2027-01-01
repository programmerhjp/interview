<template>
  <el-dialog v-model="visible" title="新建随访计划" width="520px" destroy-on-close>
    <el-form label-position="top" @submit.prevent>
      <el-form-item label="随访模板">
        <el-select v-model="templateCode" style="width: 100%">
          <el-option label="出院后 7 天基础随访（DISCHARGE_7D）" value="DISCHARGE_7D" />
        </el-select>
      </el-form-item>

      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="出院后 7 天基础随访"
        description="提交后将自动生成 3 条任务，覆盖症状问卷、体征打卡和康复评估。"
      />

      <div class="template-preview">
        <div class="preview-item">
          <span class="preview-day">D+1</span>
          <span>症状问卷</span>
        </div>
        <div class="preview-arrow">→</div>
        <div class="preview-item">
          <span class="preview-day">D+3</span>
          <span>体征打卡</span>
        </div>
        <div class="preview-arrow">→</div>
        <div class="preview-item">
          <span class="preview-day">D+7</span>
          <span>康复评估</span>
        </div>
      </div>

      <el-form-item label="开始日期（Asia/Shanghai）">
        <el-date-picker
          v-model="startDate"
          type="date"
          value-format="YYYY-MM-DD"
          format="YYYY-MM-DD"
          placeholder="请选择开始日期"
          style="width: 100%"
        />
        <div class="field-hint">可选择过去日期，用于演示回溯计划和逾期任务。</div>
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="submitting" @click="onSubmit">生成随访计划</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import {
  createPlan,
  errorMessage,
  todayShanghai,
  type PlanCreateResponse
} from '@followup/shared'

const props = defineProps<{
  modelValue: boolean
  episodeId: number | null
}>()

const emit = defineEmits<{
  (event: 'update:modelValue', value: boolean): void
  (event: 'created', plan: PlanCreateResponse): void
}>()

const visible = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value)
})

const templateCode = ref('DISCHARGE_7D')
const startDate = ref(todayShanghai())
const submitting = ref(false)

watch(
  () => props.modelValue,
  (open) => {
    if (open) {
      startDate.value = todayShanghai()
      templateCode.value = 'DISCHARGE_7D'
    }
  }
)

async function onSubmit() {
  if (!props.episodeId) {
    ElMessage.warning('缺少就诊周期')
    return
  }
  if (!startDate.value) {
    ElMessage.warning('请选择开始日期')
    return
  }

  submitting.value = true
  try {
    const plan = await createPlan({
      episodeId: props.episodeId,
      templateCode: templateCode.value,
      startDate: startDate.value
    })
    ElMessage.success(`已生成 ${plan.tasks.length} 条随访任务`)
    emit('created', plan)
    visible.value = false
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.template-preview {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin: 14px 0 18px;
  padding: 12px;
  border: 1px solid #e3ebf6;
  border-radius: 9px;
  background: #f8fbff;
}

.preview-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 5px;
  color: #526a85;
  font-size: 12px;
}

.preview-day {
  color: #245b9f;
  font-size: 15px;
  font-weight: 800;
}

.preview-arrow {
  color: #a2b5cc;
}

.field-hint {
  margin-top: 6px;
  color: #8491a2;
  font-size: 12px;
  line-height: 1.6;
}
</style>
