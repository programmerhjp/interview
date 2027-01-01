<template>
  <section class="page-container">
    <div class="page-heading">
      <div>
        <p class="eyebrow">PATIENTS</p>
        <h1>患者管理</h1>
        <p>按姓名、患者编号或脱敏手机号查找就诊周期，并快速查看档案或创建随访计划。</p>
      </div>
    </div>

    <el-card class="filter-card" shadow="never">
      <el-form inline class="filter-form" @submit.prevent>
        <el-form-item label="关键字">
          <el-input
            v-model="keyword"
            clearable
            placeholder="姓名 / 患者编号 / 脱敏手机号"
            style="width: 260px"
            @keyup.enter="onSearch"
            @clear="onSearch"
          />
        </el-form-item>
        <el-form-item label="周期状态">
          <el-select v-model="status" clearable placeholder="全部状态" style="width: 150px" @change="onSearch">
            <el-option label="全部" value="" />
            <el-option label="随访中（ACTIVE）" value="ACTIVE" />
            <el-option label="已结案（COMPLETED）" value="COMPLETED" />
            <el-option label="再入院（READMITTED）" value="READMITTED" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="onSearch">搜索</el-button>
          <el-button @click="onReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card class="list-card" shadow="never">
      <template #header>
        <div class="list-header">
          <span>共 {{ rows.length }} 个就诊周期</span>
          <el-button link type="primary" @click="load">刷新列表</el-button>
        </div>
      </template>

      <el-table
        v-loading="loading"
        :data="rows"
        row-key="episodeId"
        stripe
        empty-text="没有符合条件的患者"
      >
        <el-table-column label="患者" min-width="134">
          <template #default="{ row }">
            <el-link type="primary" underline="never" @click="goDetail(row.episodeId)">
              {{ row.patientName }}
            </el-link>
            <div class="sub-text">{{ row.patientNo }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="phoneMasked" label="手机号" width="110" />
        <el-table-column prop="deptName" label="出院科室" width="90" />
        <el-table-column label="出院标签" min-width="108" show-overflow-tooltip>
          <template #default="{ row }">{{ row.diagnosisTag || '-' }}</template>
        </el-table-column>
        <el-table-column label="出院日期" width="104">
          <template #default="{ row }">{{ formatDate(row.dischargeDate) }}</template>
        </el-table-column>
        <el-table-column label="当前状态" width="90">
          <template #default="{ row }">
            <el-tag :type="toneFor('episodeStatus', row.status)" effect="plain" size="small">
              {{ labelFor('episodeStatus', row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="activePlanCount" label="活跃计划" width="88" align="center" />
        <el-table-column prop="pendingTaskCount" label="待完成任务" width="98" align="center" />
        <el-table-column label="未结异常" width="84" align="center">
          <template #default="{ row }">
            <span :class="{ 'danger-number': row.openCaseCount > 0 }">{{ row.openCaseCount }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="164" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="goDetail(row.episodeId)">查看详情</el-button>
            <el-button link type="primary" @click="openPlan(row.episodeId)">新建计划</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <CreatePlanDialog
      v-model="planVisible"
      :episode-id="planEpisodeId"
      @created="onPlanCreated"
    />
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  errorMessage,
  formatDate,
  labelFor,
  listEpisodes,
  toneFor,
  type EpisodeListItem
} from '@followup/shared'
import CreatePlanDialog from '../components/CreatePlanDialog.vue'

const router = useRouter()
const rows = ref<EpisodeListItem[]>([])
const loading = ref(false)
const keyword = ref('')
const status = ref('')
const planVisible = ref(false)
const planEpisodeId = ref<number | null>(null)

async function load() {
  loading.value = true
  try {
    rows.value = await listEpisodes({
      keyword: keyword.value,
      status: status.value
    })
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    loading.value = false
  }
}

function onSearch() {
  load()
}

function onReset() {
  keyword.value = ''
  status.value = ''
  load()
}

function goDetail(episodeId: number) {
  router.push(`/episodes/${episodeId}`)
}

function openPlan(episodeId: number) {
  planEpisodeId.value = episodeId
  planVisible.value = true
}

function onPlanCreated() {
  load()
}

onMounted(load)
</script>

<style scoped>
.eyebrow {
  margin: 0 0 5px;
  color: #3d76bb;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.12em;
}

.filter-card {
  margin-bottom: 14px;
  border: 1px solid #e5edf7;
  border-radius: 12px;
}

.filter-form :deep(.el-form-item) {
  margin-bottom: 0;
}

.list-card {
  border: 1px solid #e5edf7;
  border-radius: 12px;
}

.list-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  color: #52657e;
  font-size: 13px;
}

.sub-text {
  margin-top: 2px;
  color: #8a98aa;
  font-size: 12px;
}

.danger-number {
  color: #c64b4b;
  font-weight: 800;
}

@media (max-width: 700px) {
  .filter-form {
    display: flex;
    flex-direction: column;
    align-items: stretch;
  }

  .filter-form :deep(.el-form-item) {
    margin-bottom: 12px;
  }
}
</style>
