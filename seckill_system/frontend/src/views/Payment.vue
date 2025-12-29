<template>
  <div class="payment-container">
    <el-card class="payment-card">
      <template #header>
        <div class="card-header">
          <span>订单支付</span>
        </div>
      </template>

      <div v-if="loading" class="loading-state">
        <el-skeleton :rows="5" animated />
      </div>

      <div v-else-if="order" class="order-info">
        <div v-if="remainingSeconds > 0" class="payment-content">
          <div class="countdown-section">
            <el-icon class="timer-icon"><Timer /></el-icon>
            <div class="countdown-timer">
              <span class="label">支付剩余时间</span>
              <span class="time">{{ countdownText }}</span>
            </div>
            <p class="hint">请在15分钟内完成支付，超时订单将自动取消</p>
          </div>

          <el-descriptions class="order-details" :column="1" border>
            <el-descriptions-item label="订单编号">{{ order.orderNo }}</el-descriptions-item>
            <el-descriptions-item label="商品名称">{{ order.skuName || '秒杀商品' }}</el-descriptions-item>
            <el-descriptions-item label="应付金额">
              <span class="amount">￥{{ order.amount || order.totalAmount }}</span>
            </el-descriptions-item>
          </el-descriptions>

          <div class="payment-methods">
            <h3>选择支付方式</h3>
            <el-radio-group v-model="paymentMethod" class="method-group">
              <el-radio label="alipay" border size="large">
                <div class="method-item">
                  <img src="https://img.alicdn.com/tfs/TB1qEueRXXXXXXLXXXXXXXXXXXX-146-34.png" alt="支付宝" height="24">
                </div>
              </el-radio>
              <el-radio label="wechat" border size="large">
                <div class="method-item">
                  <img src="https://res.wx.qq.com/a/wx_fed/assets/res/OTY0MTli.png" alt="微信支付" height="24">
                </div>
              </el-radio>
            </el-radio-group>
          </div>

          <div class="actions">
            <el-button type="primary" size="large" @click="confirmPay" :loading="paying" class="pay-btn">
              立即支付 ￥{{ order.amount || order.totalAmount }}
            </el-button>
            <el-button type="danger" size="large" @click="handleCancel" :loading="cancelling">取消订单</el-button>
            <el-button size="large" @click="goBack">返回列表</el-button>
          </div>
        </div>

        <div v-else class="timeout-state">
          <el-result icon="warning" title="订单已超时" sub-title="该订单已超过15分钟支付限时，已被系统取消">
            <template #extra>
              <el-button type="primary" @click="goBack">返回订单列表</el-button>
            </template>
          </el-result>
        </div>
      </div>

      <div v-else class="error-state">
        <el-result icon="error" title="订单不存在" sub-title="抱歉，未能找到该订单信息">
          <template #extra>
            <el-button type="primary" @click="goBack">返回订单列表</el-button>
          </template>
        </el-result>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted, computed } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import { Timer } from '@element-plus/icons-vue';
import request from '../utils/request';

const route = useRoute();
const router = useRouter();
const orderNo = route.params.orderNo;

const order = ref(null);
const loading = ref(true);
const paying = ref(false);
const cancelling = ref(false);
const paymentMethod = ref('alipay');
const remainingSeconds = ref(900); // 15 minutes default
let timer = null;

const countdownText = computed(() => {
  const m = Math.floor(remainingSeconds.value / 60);
  const s = remainingSeconds.value % 60;
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
});

const startCountdown = () => {
  if (timer) clearInterval(timer);
  
  // 计算初始剩余时间
  if (order.value && order.value.createTime) {
    // 处理各种可能的日期格式
    let createTimeStr = order.value.createTime;
    if (typeof createTimeStr === 'string' && createTimeStr.includes('T')) {
      // 已经是 ISO 格式，直接解析
    } else if (typeof createTimeStr === 'string') {
      // 替换空格为 T 以支持更多浏览器
      createTimeStr = createTimeStr.replace(' ', 'T');
    }
    
    const createTimeDate = new Date(createTimeStr);
    if (!isNaN(createTimeDate.getTime())) {
      const createTime = createTimeDate.getTime();
      const now = new Date().getTime();
      const elapsed = Math.floor((now - createTime) / 1000);
      remainingSeconds.value = Math.max(0, 900 - elapsed);
    }
  }

  if (remainingSeconds.value <= 0) return;

  timer = setInterval(() => {
    if (remainingSeconds.value > 0) {
      remainingSeconds.value--;
    } else {
      clearInterval(timer);
      ElMessage.warning('订单已超时，请重新下单');
    }
  }, 1000);
};

const fetchOrderDetail = async (retryCount = 0) => {
  loading.value = true;
  const currentOrderNo = route.params.orderNo;
  try {
    const res = await request.get(`/order/status/${currentOrderNo}`);
    if (res.code === 200) {
      order.value = res.data;
      // 如果订单已经支付，直接跳转
      if (order.value.status !== 0) {
        ElMessage.info('订单已支付');
        router.push('/orders');
      } else {
        startCountdown();
      }
    } else {
      handleFetchError(res.msg, retryCount);
    }
  } catch (error) {
    console.error('获取订单详情失败:', error);
    handleFetchError(error.message, retryCount);
  } finally {
    loading.value = false;
  }
};

const handleFetchError = (msg, retryCount) => {
  if (retryCount < 3) {
    console.log(`获取订单失败，正在进行第 ${retryCount + 1} 次重试...`);
    setTimeout(() => {
      fetchOrderDetail(retryCount + 1);
    }, 1000); // 1秒后重试
  } else {
    ElMessage.error(msg || '获取订单详情失败');
  }
};

const confirmPay = async () => {
  if (remainingSeconds.value <= 0) {
    ElMessage.error('订单已超时');
    return;
  }
  paying.value = true;
  const currentOrderNo = route.params.orderNo;
  try {
    const res = await request.post(`/order/pay/${currentOrderNo}`);
    if (res.code === 200) {
      ElMessage.success('支付成功！');
      if (timer) clearInterval(timer);
      // 支付成功后跳转到订单中心
      setTimeout(() => {
        router.push('/orders').catch(() => {
          window.location.href = '/orders';
        });
      }, 1500);
    } else {
      ElMessage.error(res.msg || '支付失败');
    }
  } catch (error) {
    console.error('支付请求失败:', error);
    ElMessage.error('支付异常，请检查网络');
  } finally {
    paying.value = false;
  }
};

const handleCancel = async () => {
  cancelling.value = true;
  const currentOrderNo = route.params.orderNo;
  try {
    const res = await request.post(`/order/cancel/${currentOrderNo}`);
    if (res.code === 200) {
      ElMessage.success('订单已成功取消');
      if (timer) clearInterval(timer);
      // 取消成功后跳转到订单中心
      setTimeout(() => {
        router.push('/orders');
      }, 1000);
    } else {
      ElMessage.error(res.msg || '取消失败');
    }
  } catch (error) {
    console.error('取消订单失败:', error);
    ElMessage.error('取消订单异常，请稍后再试');
  } finally {
    cancelling.value = false;
  }
};

const goBack = () => {
  router.push('/orders');
};

onMounted(() => {
  console.log('Payment page mounted, orderNo:', orderNo);
  if (orderNo) {
    fetchOrderDetail();
  } else {
    ElMessage.error('参数错误');
    router.push('/orders');
  }
});

onUnmounted(() => {
  if (timer) clearInterval(timer);
});
</script>

<style scoped>
.payment-container {
  padding: 40px 20px;
  display: flex;
  justify-content: center;
}
.payment-card {
  width: 100%;
  max-width: 600px;
}
.order-info {
  margin-top: 10px;
}
.payment-content {
  display: flex;
  flex-direction: column;
}
.countdown-section {
  background: linear-gradient(135deg, #fef0f0 0%, #fff1f1 100%);
  border: 1px solid #ffdbdb;
  padding: 30px;
  border-radius: 12px;
  text-align: center;
  margin-bottom: 30px;
}
.timer-icon {
  font-size: 48px;
  color: #f56c6c;
  margin-bottom: 15px;
}
.countdown-timer {
  display: flex;
  flex-direction: column;
  align-items: center;
}
.countdown-timer .label {
  font-size: 14px;
  color: #909399;
  margin-bottom: 5px;
}
.countdown-timer .time {
  font-size: 42px;
  font-weight: bold;
  color: #f56c6c;
  font-family: 'Courier New', Courier, monospace;
}
.hint {
  margin-top: 15px;
  font-size: 13px;
  color: #f89898;
}
.order-details {
  margin-bottom: 30px;
}
.amount {
  color: #f56c6c;
  font-size: 24px;
  font-weight: bold;
}
.payment-methods {
  margin-bottom: 30px;
}
.payment-methods h3 {
  font-size: 16px;
  color: #303133;
  margin-bottom: 20px;
}
.method-group {
  display: flex;
  flex-wrap: wrap;
  gap: 15px;
}
.method-item {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 5px 10px;
}
.actions {
  display: flex;
  gap: 20px;
  justify-content: center;
}
.pay-btn {
  padding: 12px 40px;
  font-size: 18px;
  height: auto;
}
.timeout-state {
  padding: 40px 0;
}
.loading-state, .error-state {
  padding: 40px 0;
}
</style>
