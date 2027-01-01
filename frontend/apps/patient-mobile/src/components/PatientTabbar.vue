<template>
  <van-tabbar route fixed class="patient-tabbar">
    <van-tabbar-item to="/" icon="todo-list-o">今日待办</van-tabbar-item>
    <van-tabbar-item to="/history" icon="records-o">历史记录</van-tabbar-item>
    <van-tabbar-item icon="exchange" @click="goNurse">切换医护端</van-tabbar-item>
  </van-tabbar>
</template>

<script setup lang="ts">
function goNurse() {
  window.location.href = '/'
}
</script>
