<template>
  <main class="shell">
    <el-card class="card" shadow="never">
      <template #header>
        <div class="header">
          <span class="brand">随访工作台</span>
          <el-tag type="info" effect="plain">Day 1 · 医护端空壳</el-tag>
        </div>
      </template>
      <h1>医护工作台即将上线</h1>
      <p class="subtitle">
        Day 1 仅部署工程空壳与认证、计划、提交、规则、处置接口。业务页面将在 Day 2 完成。
      </p>
      <div class="links">
        <el-button type="primary" tag="a" href="/api/v1/health" target="_blank">查看健康检查</el-button>
        <el-button tag="a" href="/m/">进入患者端空壳</el-button>
      </div>
      <el-alert
        class="alert"
        title="临时演示环境"
        type="warning"
        :closable="false"
        show-icon
        description="当前无域名、无 HTTPS，仅使用虚构数据。测试账号与演示数据重置由后端 demo profile 提供。"
      />
    </el-card>
  </main>
</template>

<style scoped>
.shell {
  min-height: 100vh;
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, #eef4ff 0%, #f7fafc 55%, #eefaf6 100%);
  padding: 24px;
  box-sizing: border-box;
}
.card {
  width: min(680px, 100%);
  border-radius: 14px;
}
.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.brand {
  font-size: 18px;
  font-weight: 700;
  color: #1f3a5f;
  letter-spacing: 0.04em;
}
h1 {
  margin: 4px 0 12px;
  font-size: 28px;
  color: #1d2b3a;
}
.subtitle {
  color: #56677a;
  line-height: 1.8;
  margin: 0 0 20px;
}
.links {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 22px;
}
.alert {
  border-radius: 8px;
}
</style>
