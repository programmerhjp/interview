<template>
  <main class="patient-shell">
    <section class="hero">
      <p class="eyebrow">随访工作台</p>
      <h1>您好，今天也要记得完成随访</h1>
      <p class="subtitle">
        Day 1 仅部署患者端工程空壳。今日待办、问卷填写和体征打卡将在 Day 2 上线。
      </p>
      <van-button type="primary" block round tag="a" href="/">返回医护端空壳</van-button>
    </section>
    <van-cell-group inset class="tips">
      <van-cell title="当前环境" value="临时演示" />
      <van-cell title="访问地址" value="/m/" />
      <van-cell title="数据说明" value="全部为虚构数据" />
    </van-cell-group>
  </main>
</template>

<style scoped>
.patient-shell {
  min-height: 100vh;
  background: linear-gradient(180deg, #eaf6ff 0%, #f7fbff 42%, #ffffff 100%);
  padding: 32px 0 40px;
  box-sizing: border-box;
}
.hero {
  padding: 8px 24px 28px;
}
.eyebrow {
  margin: 0 0 8px;
  color: #2f80ed;
  font-weight: 700;
  letter-spacing: 0.08em;
}
h1 {
  margin: 0 0 14px;
  color: #172b4d;
  font-size: 28px;
  line-height: 1.35;
}
.subtitle {
  color: #5b6b7f;
  line-height: 1.75;
  margin: 0 0 22px;
}
.tips {
  margin-top: 8px;
  overflow: hidden;
  border-radius: 12px;
}
</style>
