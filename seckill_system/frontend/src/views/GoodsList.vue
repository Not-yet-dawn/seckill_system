<template>
  <div class="goods-page">
    <!-- 分类导航栏 -->
    <div class="category-sidebar">
      <div class="category-menu">
        <div class="category-item all-goods" :class="{ active: !selectedCategoryIds.length }" @click="resetFilter">
          <el-icon><Menu /></el-icon>
          <span>全部商品</span>
        </div>
        
        <div 
          v-for="c1 in categories" 
          :key="c1.id" 
          class="category-item-container"
          @mouseenter="activeCategory = c1"
          @mouseleave="activeCategory = null"
        >
          <div class="category-item" :class="{ active: isParentActive(c1) }">
            <span class="category-name">{{ c1.name }}</span>
            <el-icon class="arrow-icon"><ArrowRight /></el-icon>
          </div>
          
          <!-- 二级/三级悬浮面板 -->
          <transition name="fade-slide">
            <div v-if="activeCategory === c1" class="category-panel">
              <div class="panel-header">
                <span class="panel-title">{{ c1.name }}</span>
                <el-button link type="primary" @click="handleCategoryClick(c1)">查看全部 ></el-button>
              </div>
              <div class="panel-content">
                <div v-for="c2 in c1.children" :key="c2.id" class="sub-category-group">
                  <div class="c2-title" @click="handleCategoryClick(c2)">
                    {{ c2.name }}
                    <el-icon><ArrowRight /></el-icon>
                  </div>
                  <div class="c3-links">
                    <span 
                      v-for="c3 in c2.children" 
                      :key="c3.id" 
                      class="c3-tag"
                      :class="{ active: selectedCategoryIds.includes(c3.id) }"
                      @click="handleCategoryClick(c3)"
                    >
                      {{ c3.name }}
                    </span>
                  </div>
                </div>
              </div>
            </div>
          </transition>
        </div>
      </div>
    </div>

    <!-- 商品列表展示 -->
    <div class="goods-content">
      <div class="filter-bar" v-if="selectedCategoryName">
        <el-tag closable @close="resetFilter" type="primary" effect="plain">
          当前分类: {{ selectedCategoryName }}
        </el-tag>
      </div>
      
      <el-empty v-if="!loading && (!spus || spus.length === 0)" description="暂无秒杀商品" />
      <el-row v-else :gutter="20" v-loading="loading">
        <el-col v-for="item in filteredSpus" :key="item.id" :xs="12" :sm="8" :md="6" :lg="6">
          <el-card class="goods-card" :body-style="{ padding: '0px' }" shadow="hover">
            <div class="image-wrapper" @click="goToDetail(item.id)">
              <img 
                :src="item.coverImageUrl || '/picture.png'" 
                class="image" 
                @error="(e) => e.target.src = '/picture.png'"
              />
              <div class="image-overlay">
                <el-button type="primary" round>立即抢购</el-button>
              </div>
            </div>
            <div class="goods-info">
              <div class="goods-title" @click="goToDetail(item.id)">{{ item.name }}</div>
              <div class="goods-bottom">
                <div class="price-box">
                  <span class="price-symbol">￥</span>
                  <span class="price-value">{{ getMinPrice(item.skus) }}</span>
                  <span class="price-suffix">起</span>
                </div>
                <div class="brand-tag">{{ item.brand }}</div>
              </div>
            </div>
          </el-card>
        </el-col>
      </el-row>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue';
import { useRouter } from 'vue-router';
import { ArrowRight, Menu } from '@element-plus/icons-vue';
import request from '../utils/request';

const router = useRouter();
const spus = ref([]);
const categories = ref([]);
const activeCategory = ref(null);
const selectedCategoryIds = ref([]);
const selectedCategoryName = ref('');
const loading = ref(false);

const fetchCategories = async () => {
  try {
    const res = await request.get('/order/category/tree');
    categories.value = res.data || [];
  } catch (error) {
    console.error('Failed to fetch categories:', error);
  }
};

const fetchGoods = async () => {
  loading.value = true;
  try {
    const res = await request.get('/stock/goods/list');
    spus.value = res.data || [];
  } catch (error) {
    console.error('Failed to fetch goods:', error);
  } finally {
    loading.value = false;
  }
};

const filteredSpus = computed(() => {
  if (selectedCategoryIds.value.length === 0) return spus.value;
  return spus.value.filter(spu => selectedCategoryIds.value.includes(spu.categoryId));
});

const resetFilter = () => {
  selectedCategoryIds.value = [];
  selectedCategoryName.value = '';
};

const handleCategoryClick = (category) => {
  const ids = [];
  selectedCategoryName.value = category.name;
  const collectIds = (cat) => {
    if (cat.children && cat.children.length > 0) {
      cat.children.forEach(collectIds);
    } else {
      ids.push(cat.id);
    }
  };
  collectIds(category);
  selectedCategoryIds.value = ids;
  activeCategory.value = null;
};

const isParentActive = (c1) => {
  if (!selectedCategoryIds.value.length) return false;
  const ids = [];
  const collectIds = (cat) => {
    if (cat.children && cat.children.length > 0) {
      cat.children.forEach(collectIds);
    } else {
      ids.push(cat.id);
    }
  };
  collectIds(c1);
  return ids.some(id => selectedCategoryIds.value.includes(id));
};

const getMinPrice = (skus) => {
  if (!skus || skus.length === 0) return 0;
  return Math.min(...skus.map(s => Number(s.seckillPrice || s.price)));
};

const goToDetail = (id) => {
  router.push(`/goods/${id}`);
};

onMounted(() => {
  fetchCategories();
  fetchGoods();
});
</script>

<style scoped>
.goods-page {
  display: flex;
  padding: 24px;
  gap: 24px;
  background-color: #f8f9fa;
  min-height: calc(100vh - 60px);
}

/* 侧边栏样式 */
.category-sidebar {
  width: 220px;
  background: #fff;
  border-radius: 12px;
  box-shadow: 0 4px 16px rgba(0, 0, 0, 0.05);
  position: relative;
  height: fit-content;
  z-index: 100;
}

.category-menu {
  padding: 8px 0;
}

.category-item {
  padding: 14px 20px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  cursor: pointer;
  transition: all 0.25s ease;
  font-size: 15px;
  color: #333;
  margin: 4px 8px;
  border-radius: 8px;
}

.category-item:hover {
  background-color: #ecf5ff;
  color: #409eff;
}

.category-item.active {
  background-color: #409eff;
  color: #fff;
}

.category-item.all-goods {
  font-weight: bold;
  border-bottom: 1px solid #f0f0f0;
  margin-bottom: 12px;
  border-radius: 8px;
}

.arrow-icon {
  font-size: 12px;
  opacity: 0.5;
}

/* 悬浮面板样式 */
.category-panel {
  position: absolute;
  left: 212px;
  top: 0;
  width: 600px;
  min-height: 100%;
  background: #fff;
  box-shadow: 12px 4px 24px rgba(0, 0, 0, 0.1);
  border-radius: 0 12px 12px 12px;
  padding: 24px;
  border: 1px solid #ebeef5;
}

.panel-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 24px;
  padding-bottom: 12px;
  border-bottom: 1px solid #f2f6fc;
}

.panel-title {
  font-size: 18px;
  font-weight: 600;
  color: #303133;
}

.panel-content {
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.sub-category-group {
  display: flex;
  gap: 16px;
}

.c2-title {
  width: 100px;
  font-weight: bold;
  font-size: 14px;
  color: #333;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: flex-end;
  flex-shrink: 0;
  padding-top: 4px;
}

.c2-title:hover {
  color: #409eff;
}

.c3-links {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  flex: 1;
}

.c3-tag {
  padding: 4px 12px;
  background-color: #f5f7fa;
  border-radius: 4px;
  font-size: 13px;
  color: #606266;
  cursor: pointer;
  transition: all 0.2s;
}

.c3-tag:hover {
  background-color: #409eff;
  color: #fff;
}

.c3-tag.active {
  background-color: #409eff;
  color: #fff;
}

/* 商品列表内容区 */
.goods-content {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.filter-bar {
  display: flex;
  align-items: center;
  height: 40px;
}

.goods-card {
  border-radius: 12px;
  overflow: hidden;
  transition: transform 0.3s ease;
  border: none;
  background: #fff;
}

.goods-card:hover {
  transform: translateY(-5px);
}

.image-wrapper {
  position: relative;
  width: 100%;
  padding-bottom: 100%; /* 1:1 Aspect Ratio */
  overflow: hidden;
  cursor: pointer;
}

.image {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.5s ease;
}

.goods-card:hover .image {
  transform: scale(1.1);
}

.image-overlay {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  background: rgba(0, 0, 0, 0.2);
  display: flex;
  align-items: center;
  justify-content: center;
  opacity: 0;
  transition: opacity 0.3s;
}

.image-wrapper:hover .image-overlay {
  opacity: 1;
}

.goods-info {
  padding: 16px;
}

.goods-title {
  font-size: 15px;
  font-weight: 500;
  color: #303133;
  line-height: 1.4;
  height: 42px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  margin-bottom: 12px;
  cursor: pointer;
}

.goods-title:hover {
  color: #409eff;
}

.goods-bottom {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
}

.price-box {
  color: #f56c6c;
}

.price-symbol {
  font-size: 14px;
  font-weight: bold;
}

.price-value {
  font-size: 22px;
  font-weight: bold;
}

.price-suffix {
  font-size: 12px;
  margin-left: 2px;
  color: #909399;
}

.brand-tag {
  font-size: 12px;
  color: #909399;
  background: #f4f4f5;
  padding: 2px 8px;
  border-radius: 4px;
}

/* 动画效果 */
.fade-slide-enter-active,
.fade-slide-leave-active {
  transition: all 0.3s ease;
}

.fade-slide-enter-from,
.fade-slide-leave-to {
  opacity: 0;
  transform: translateX(-10px);
}
</style>
