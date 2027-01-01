<template>
  <main class="patient-page">
    <header class="history-head">
      <p>随访工作台 · 患者端</p>
      <h1>历史记录</h1>
      <span>查看已提交的问卷与体征打卡</span>
    </header>

    <div v-if="loading" class="loading-wrap">
      <van-loading color="#2d7ad6" vertical>正在加载历史记录…</van-loading>
    </div>

    <div v-else-if="error" class="empty-wrap">
      <van-empty image="network" :description="error">
        <van-button type="primary" size="small" round @click="load">重新加载</van-button>
      </van-empty>
    </div>

    <div v-else-if="items.length === 0" class="empty-wrap">
      <van-empty description="还没有提交记录，完成问卷后会显示在这里">
        <van-button type="primary" plain size="small" round @click="router.replace('/')">
          返回今日待办
        </van-button>
      </van-empty>
    </div>

    <template v-else>
      <div class="record-list">
        <article v-for="item in items" :key="item.submissionId" class="record-card">
          <div class="record-head">
            <van-tag :type="tagType(toneFor('taskType', item.taskType))" plain>
              {{ labelFor('taskType', item.taskType) }}
            </van-tag>
            <span class="record-time">{{ formatDateTime(item.submittedAt) }}</span>
          </div>
          <h2>{{ item.taskTitle || '随访任务' }}</h2>

          <div v-if="answerItems(item).length" class="answer-grid">
            <div v-for="answer in answerItems(item)" :key="answer.key" class="answer-item">
              <span class="answer-label">{{ answer.label }}</span>
              <span class="answer-value">{{ answer.value }}</span>
            </div>
          </div>

          <div v-if="item.freeText" class="message-block">
            <span>本人留言</span>
            <p>{{ item.freeText }}</p>
          </div>

          <div class="record-footer">
            <van-tag :type="item.needsFollowup ? 'warning' : 'success'" plain>
              {{ item.needsFollowup ? '已同步责任护士跟进' : '已归档' }}
            </van-tag>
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
  buildAnswerItems,
  errorMessage,
  formatDateTime,
  getPatientHistory,
  labelFor,
  toneFor,
  type PatientHistoryItem
} from '@followup/shared'
import PatientTabbar from '../components/PatientTabbar.vue'
import ComplianceFooter from '../components/ComplianceFooter.vue'

const router = useRouter()
const items = ref<PatientHistoryItem[]>([])
const loading = ref(true)
const error = ref('')

function tagType(tone: ReturnType<typeof toneFor>) {
  return tone === 'info' ? 'default' : tone
}

function answerItems(item: PatientHistoryItem) {
  return buildAnswerItems(item.formSchema, item.answers)
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    items.value = await getPatientHistory()
  } catch (requestError) {
    error.value = errorMessage(requestError)
    showToast(error.value)
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.history-head {
  margin-bottom: 16px;
  padding: 8px 4px 0;
}

.history-head p {
  margin: 0 0 8px;
  color: #3a78c2;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.06em;
}

.history-head h1 {
  margin: 0 0 6px;
  color: #1e3858;
  font-size: 27px;
}

.history-head span {
  color: #8998aa;
  font-size: 13px;
}

.loading-wrap {
  display: grid;
  place-items: center;
  min-height: 280px;
}

.empty-wrap {
  padding-top: 24px;
}

.record-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.record-card {
  padding: 15px 15px 13px;
  border: 1px solid #e6edf6;
  border-radius: 14px;
  background: #fff;
  box-shadow: 0 4px 12px rgba(36, 65, 102, 0.04);
}

.record-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
}

.record-time {
  color: #95a1b1;
  font-size: 11px;
}

.record-card h2 {
  margin: 12px 0 12px;
  color: #233b58;
  font-size: 16px;
  line-height: 1.5;
}

.answer-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px 10px;
  padding: 11px 2px 2px;
  border-top: 1px solid #f0f4f9;
}

.answer-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.answer-label {
  color: #8a98a9;
  font-size: 11px;
  line-height: 1.4;
}

.answer-value {
  color: #39506c;
  font-size: 13px;
  line-height: 1.5;
  word-break: break-word;
}

.message-block {
  margin-top: 12px;
  padding: 10px 11px;
  border-radius: 8px;
  background: #f7faff;
}

.message-block span {
  color: #7e8fa4;
  font-size: 11px;
}

.message-block p {
  margin: 5px 0 0;
  color: #415670;
  font-size: 13px;
  line-height: 1.75;
  white-space: pre-wrap;
}

.record-footer {
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px solid #f0f4f9;
  text-align: right;
}
</style>
