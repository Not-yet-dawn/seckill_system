<template>
  <el-container class="layout-container">
    <el-header class="header">
      <div class="logo">秒杀系统</div>
      <div class="user-info">
        <span>{{ username }}</span>
        <el-button link @click="handleLogout">退出登录</el-button>
      </div>
    </el-header>
    <el-container>
      <el-aside width="200px">
        <el-menu
          :default-active="$route.path"
          router
          class="el-menu-vertical"
        >
          <el-menu-item index="/goods">
            <el-icon><Goods /></el-icon>
            <span>秒杀商品</span>
          </el-menu-item>
          <el-menu-item index="/orders">
            <el-icon><List /></el-icon>
            <span>我的订单</span>
          </el-menu-item>
        </el-menu>
      </el-aside>
      <el-main>
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import { Goods, List } from '@element-plus/icons-vue';

const router = useRouter();
const getUserInfo = () => {
  const info = localStorage.getItem('userInfo');
  if (info && info !== 'undefined') {
    try {
      return JSON.parse(info);
    } catch (e) {
      console.error('Failed to parse userInfo', e);
    }
  }
  return {};
};
const userInfo = getUserInfo();
const username = computed(() => userInfo.username || '未知用户');

const handleLogout = () => {
  localStorage.removeItem('token');
  localStorage.removeItem('userInfo');
  ElMessage.success('已退出登录');
  router.push('/login');
};
</script>

<style scoped>
.layout-container {
  height: 100vh;
}
.header {
  background-color: #409eff;
  color: white;
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 0 20px;
}
.logo {
  font-size: 20px;
  font-weight: bold;
}
.user-info {
  display: flex;
  align-items: center;
  gap: 15px;
}
.user-info :deep(.el-button) {
  color: white;
}
.el-menu-vertical {
  height: 100%;
}
</style>
