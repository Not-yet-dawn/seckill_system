<template>
  <div class="order-list">
    <el-card>
      <template #header>
        <div class="card-header">
          <span>我的订单</span>
          <el-button type="primary" link @click="fetchOrders">刷新</el-button>
        </div>
      </template>
      <el-table :data="orders" style="width: 100%" v-loading="loading">
        <el-table-column prop="orderNo" label="订单号" width="200" />
        <el-table-column prop="skuName" label="商品名称" />
        <el-table-column prop="amount" label="订单金额">
          <template #default="scope">
            ￥{{ scope.row.amount }}
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态">
          <template #default="scope">
            <el-tag :type="getStatusType(scope.row.status)">
              {{ getStatusText(scope.row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="下单时间" width="180" />
        <el-table-column label="操作" width="180">
          <template #default="scope">
            <div class="operation-buttons">
              <el-button v-if="scope.row.status === 0" type="primary" size="small" @click="handlePay(scope.row)">去支付</el-button>
              <el-button v-if="scope.row.status === 0" type="danger" size="small" @click="handleCancel(scope.row)">取消订单</el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessage, ElMessageBox } from 'element-plus';
import request from '../utils/request';

const router = useRouter();
const orders = ref([]);
const loading = ref(false);

const fetchOrders = async () => {
  loading.value = true;
  try {
    const res = await request.get('/order/list');
    // 过滤掉已取消的订单（状态码为 3，对应后端 OrderStatusEnum.CANCELED）
    // 虽然我们现在采取物理删除策略，但保留过滤逻辑作为双重保险
    orders.value = (res.data || []).filter(order => order.status !== 3);
  } catch (error) {
    console.error(error);
  } finally {
    loading.value = false;
  }
};

const getStatusText = (status) => {
  const map = {
    0: '待支付',
    1: '已支付',
    2: '已完成',
    3: '已取消',
    4: '已退款'
  };
  return map[status] || '未知';
};

const getStatusType = (status) => {
  const map = {
    0: 'warning',
    1: 'success',
    2: 'success',
    3: 'info',
    4: 'danger'
  };
  return map[status] || 'info';
};

const handlePay = (order) => {
  console.log('Redirecting to payment page, orderNo:', order.orderNo);
  if (order && order.orderNo) {
    // 使用命名路由进行跳转，更加优雅
    router.push({
      name: 'Payment',
      params: { orderNo: String(order.orderNo) }
    }).catch(err => {
      console.error('Navigation failed:', err);
      // 如果命名路由失败，尝试路径跳转
      router.push(`/payment/${order.orderNo}`);
    });
  } else {
    ElMessage.error('订单信息不完整');
  }
};

const handleCancel = async (order) => {
  try {
    await ElMessageBox.confirm(
      '确定要取消该订单吗？取消后库存将返还，您可以重新抢购。',
      '提示',
      {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning',
      }
    );
    
    const res = await request.post(`/order/cancel/${order.orderNo}`);
    if (res.code === 200) {
      ElMessage.success('订单已成功取消');
      fetchOrders();
    } else {
      ElMessage.error(res.msg || '取消失败');
    }
  } catch (error) {
    if (error !== 'cancel') {
      console.error('取消订单异常:', error);
      ElMessage.error('系统异常，请稍后再试');
    }
  }
};

onMounted(() => {
  fetchOrders();
});
</script>

<style scoped>
.order-list {
  padding: 20px;
}
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.operation-buttons {
  display: flex;
  gap: 8px;
}
</style>
