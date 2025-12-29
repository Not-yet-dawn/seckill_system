<template>
  <div class="goods-detail" v-if="spu">
    <el-card>
      <el-row :gutter="40">
        <el-col :span="10">
          <img 
            :src="selectedSku?.imgUrl || spu.coverImageUrl || '/picture.png'" 
            class="detail-image" 
            @error="(e) => e.target.src = '/picture.png'"
          />
        </el-col>
        <el-col :span="14">
          <h1>{{ spu.name }}</h1>
          <p class="description">{{ spu.description }}</p>
          
          <div class="price-section" v-if="selectedSku">
            <span class="seckill-price">秒杀价: ￥{{ selectedSku.seckillPrice }}</span>
            <span class="original-price">原价: ￥{{ selectedSku.price }}</span>
          </div>

          <!-- 规格选择 -->
          <div class="spec-section" v-for="(options, specName) in specMap" :key="specName">
            <div class="spec-title">{{ specName }}:</div>
            <div class="spec-options">
              <el-button 
                v-for="option in options" 
                :key="option"
                :type="currentSpecs[specName] === option ? 'primary' : ''"
                :disabled="isOptionDisabled(specName, option)"
                @click="selectSpec(specName, option)"
              >
                {{ option }}
              </el-button>
            </div>
          </div>

          <div class="info-section" v-if="selectedSku">
            <p>活动状态: <el-tag :type="statusTagType">{{ statusText }}</el-tag></p>
          </div>

          <div class="action-section">
            <el-button type="danger" size="large" :disabled="!canSeckill" @click="handleSeckill" :loading="loading">
              {{ seckillBtnText }}
            </el-button>
          </div>
        </el-col>
      </el-row>
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import request from '../utils/request';

const route = useRoute();
const router = useRouter();
const spu = ref(null);
const loading = ref(false);
const currentSpecs = ref({}); // 当前选择的规格

const fetchDetail = async () => {
  try {
    const res = await request.get(`/stock/goods/detail/${route.params.id}`);
    spu.value = res.data;
    // 默认选择第一个有库存的 SKU
    if (spu.value && spu.value.skus && spu.value.skus.length > 0) {
      const defaultSku = spu.value.skus.find(s => s.stock > 0) || spu.value.skus[0];
      const specs = JSON.parse(defaultSku.specJson || '{}');
      currentSpecs.value = { ...specs };
    }
  } catch (error) {
    console.error(error);
  }
};

// 解析规格图谱
const specMap = computed(() => {
  const map = {};
  if (!spu.value || !spu.value.skus) return map;
  
  spu.value.skus.forEach(sku => {
    const specs = JSON.parse(sku.specJson || '{}');
    Object.keys(specs).forEach(key => {
      if (!map[key]) map[key] = new Set();
      map[key].add(specs[key]);
    });
  });
  
  // 转换为数组
  Object.keys(map).forEach(key => {
    map[key] = Array.from(map[key]);
  });
  return map;
});

// 当前匹配的 SKU
const selectedSku = computed(() => {
  if (!spu.value || !spu.value.skus) return null;
  return spu.value.skus.find(sku => {
    const specs = JSON.parse(sku.specJson || '{}');
    return Object.keys(currentSpecs.value).every(key => specs[key] === currentSpecs.value[key]);
  });
});

const isOptionDisabled = (specName, option) => {
  if (!spu.value || !spu.value.skus) return false;
  // 检查如果选择了这个规格，是否还有库存 > 0 的 SKU
  const tempSpecs = { ...currentSpecs.value, [specName]: option };
  return !spu.value.skus.some(sku => {
    const specs = JSON.parse(sku.specJson || '{}');
    // 匹配当前已选的所有规格（除了当前正在检查的这个维度）
    const match = Object.keys(tempSpecs).every(key => specs[key] === tempSpecs[key]);
    return match && sku.stock > 0;
  });
};

const selectSpec = (name, val) => {
  currentSpecs.value[name] = val;
};

const statusText = computed(() => {
  if (!selectedSku.value) return '请选择规格';
  const now = new Date().getTime();
  const startTime = new Date(selectedSku.value.startTime).getTime();
  const endTime = new Date(selectedSku.value.endTime).getTime();
  
  if (now < startTime) return '未开始';
  if (now > endTime) return '已结束';
  if (selectedSku.value.stock <= 0) return '已抢光';
  return '进行中';
});

const statusTagType = computed(() => {
  const text = statusText.value;
  if (text === '未开始') return 'info';
  if (text === '进行中') return 'success';
  return 'danger';
});

const canSeckill = computed(() => {
  return selectedSku.value && statusText.value === '进行中' && selectedSku.value.stock > 0;
});

const seckillBtnText = computed(() => {
  if (!selectedSku.value) return '请选择规格';
  const text = statusText.value;
  if (text === '未开始') return '尚未开始';
  if (text === '已结束') return '活动已结束';
  if (text === '已抢光') return '已抢光';
  return '立即抢购';
});

const handleSeckill = async () => {
  if (!selectedSku.value) return;
  loading.value = true;
  try {
    const res = await request.post('/order/seckill', {
      skuId: String(selectedSku.value.id),
      activityId: String(selectedSku.value.activityId),
      quantity: 1,
      amount: String(Number(selectedSku.value.seckillPrice) * 1)
    });
    
    if (res.code === 200) {
      ElMessage.success('下单成功，请支付');
      router.push({
        name: 'Payment',
        params: { orderNo: String(res.data) }
      });
    } else {
      ElMessage.error(res.msg || '秒杀失败');
    }
  } catch (error) {
    console.error(error);
    ElMessage.error('系统繁忙，请稍后再试');
  } finally {
    loading.value = false;
  }
};

onMounted(() => {
  fetchDetail();
});
</script>

<style scoped>
.goods-detail {
  padding: 20px;
  max-width: 1200px;
  margin: 0 auto;
}
.detail-image {
  width: 100%;
  border-radius: 8px;
}
.description {
  color: #606266;
  margin: 20px 0;
}
.price-section {
  background: #f5f7fa;
  padding: 20px;
  border-radius: 8px;
  margin-bottom: 20px;
}
.seckill-price {
  color: #f56c6c;
  font-size: 28px;
  font-weight: bold;
}
.original-price {
  color: #909399;
  text-decoration: line-through;
  margin-left: 15px;
}
.spec-section {
  margin-bottom: 20px;
}
.spec-title {
  font-weight: bold;
  margin-bottom: 10px;
}
.spec-options .el-button {
  margin-right: 10px;
  margin-bottom: 10px;
}
.info-section {
  margin: 20px 0;
}
.action-section {
  margin-top: 30px;
}
</style>
