-- =========================================================================================================
-- 秒杀系统业务数据库初始化脚本
-- 创建 seckill_system 数据库及所有业务表结构（不含测试数据）
-- 执行顺序：第2步
-- =========================================================================================================

SET NAMES utf8mb4;
DROP DATABASE IF EXISTS `seckill_system`;
CREATE DATABASE `seckill_system` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE `seckill_system`;

-- =========================================================================================================
-- 1. 用户表 (user)
-- =========================================================================================================
CREATE TABLE IF NOT EXISTS `user` (
  `id` BIGINT NOT NULL COMMENT '用户ID(分布式唯一ID)',
  `username` VARCHAR(50) NOT NULL COMMENT '用户名',
  `email` VARCHAR(100) NOT NULL COMMENT '邮箱地址，全局唯一',
  `phone` VARCHAR(20) DEFAULT NULL COMMENT '手机号',
  `password` CHAR(60) NOT NULL COMMENT 'BCrypt 加密密码（固定60字符）',
  `avatar_url` VARCHAR(255) DEFAULT NULL COMMENT '头像URL',
  `deleted` TINYINT UNSIGNED DEFAULT 0 COMMENT '逻辑删除标志：0=未删除 1=已删除',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_email` (`email`),
  UNIQUE KEY `uk_phone` (`phone`),
  INDEX `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表（逻辑删除）';

-- =========================================================================================================
-- 2. 商品分类表 (category)
-- =========================================================================================================
CREATE TABLE IF NOT EXISTS `category` (
  `id` BIGINT NOT NULL COMMENT '分类ID(分布式唯一ID)',
  `parent_id` BIGINT NOT NULL DEFAULT 0 COMMENT '父分类ID（0表示一级分类）',
  `name` VARCHAR(50) NOT NULL COMMENT '分类名称',
  `level` TINYINT UNSIGNED NOT NULL COMMENT '分类级别（1, 2, 3...）',
  `sort_order` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '排序值',
  `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '状态：1=启用 0=禁用',
  `icon_url` VARCHAR(255) DEFAULT NULL COMMENT '分类图标URL',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_parent_name` (`parent_id`, `name`),
  INDEX `idx_level_sort` (`level`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品分类表（树状结构）';

-- =========================================================================================================
-- 3. SPU表 (spu) - 合并了原spu_detail表
-- =========================================================================================================
CREATE TABLE IF NOT EXISTS `spu` (
  `id` BIGINT NOT NULL COMMENT 'SPU ID(分布式唯一ID)',
  `name` VARCHAR(100) NOT NULL COMMENT '商品名称',
  `category_id` BIGINT NOT NULL COMMENT '分类ID',
  `brand` VARCHAR(50) NOT NULL COMMENT '品牌名称',
  `cover_image_url` VARCHAR(255) NOT NULL COMMENT '商品封面图URL',
  `banner_image_urls` JSON COMMENT '轮播图URL数组',
  `description` TEXT NOT NULL COMMENT '商品描述信息',
  `detail_html` LONGTEXT COMMENT '商品详情HTML',
  `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '状态：1=上架 0=下架',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  INDEX `idx_category` (`category_id`),
  INDEX `idx_brand_status` (`brand`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品SPU表（基础信息+详情合并）';

-- =========================================================================================================
-- 4. SKU表 (sku)
-- =========================================================================================================
CREATE TABLE IF NOT EXISTS `sku` (
  `id` BIGINT NOT NULL COMMENT 'SKU ID(分布式唯一ID)',
  `spu_id` BIGINT NOT NULL COMMENT 'SPU ID',
  `sku_name` VARCHAR(128) NOT NULL COMMENT 'SKU 名称',
  `spec_json` JSON COMMENT '规格属性（JSON格式）',
  `origin_price` BIGINT UNSIGNED NOT NULL COMMENT '原价（单位：分）',
  `img_url` VARCHAR(255) DEFAULT NULL COMMENT '主图URL',
  `album_image_urls` JSON COMMENT '相册图片URL数组',
  `status` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '状态：1=上架 0=下架',
  `weight` DECIMAL(10,3) DEFAULT NULL COMMENT '重量（kg）',
  `volume` DECIMAL(10,3) DEFAULT NULL COMMENT '体积（m³）',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  INDEX `idx_spu_status` (`spu_id`, `status`),
  INDEX `idx_origin_price` (`origin_price`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='SKU表';

-- =========================================================================================================
-- 5. 库存表 (stock) - 乐观锁核心
-- =========================================================================================================
CREATE TABLE IF NOT EXISTS `stock` (
  `sku_id` BIGINT NOT NULL COMMENT 'SKU ID（主键）',
  `total` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '总库存（业务基准，不可省略）',
  `available` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '可用库存（可售，实时扣减）',
  `frozen` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '冻结库存（待支付状态下的占用库存）',
  `locked` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '锁定库存（其他原因锁定）',
  `version` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`sku_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='库存表（乐观锁 + 多级库存状态）';

-- =========================================================================================================
-- 6. 秒杀活动表 (seckill_activity)
-- =========================================================================================================
CREATE TABLE IF NOT EXISTS `seckill_activity` (
  `id` BIGINT NOT NULL COMMENT '活动ID(分布式唯一ID)',
  `sku_id` BIGINT NOT NULL COMMENT 'SKU ID',
  `name` VARCHAR(64) NOT NULL COMMENT '活动名称',
  `seckill_price` BIGINT UNSIGNED NOT NULL COMMENT '秒杀价（单位：分）',
  `start_time` DATETIME NOT NULL COMMENT '开始时间',
  `end_time` DATETIME NOT NULL COMMENT '结束时间',
  `total_stock` INT UNSIGNED NOT NULL COMMENT '活动总库存（用于Redis预热）',
  `limit_per_user` INT UNSIGNED NOT NULL DEFAULT 1 COMMENT '每用户限购数量',
  `status` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '状态：0=未开始 1=进行中 2=已结束 3=已下线',
  `max_concurrent` INT UNSIGNED DEFAULT 1000 COMMENT '最大并发数限制',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sku_active` (`sku_id`, `status`),
  INDEX `idx_time_status` (`start_time`, `end_time`, `status`) COMMENT '活动时间状态查询',
  INDEX `idx_status_time` (`status`, `start_time`) COMMENT '状态和时间范围查询',
  INDEX `idx_status_end_time` (`status`, `end_time`) COMMENT '状态和结束时间查询'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='秒杀活动表（Redis预热支持）';

-- =========================================================================================================
-- 7. 秒杀订单表 (seckill_order) - DB防线
-- =========================================================================================================
CREATE TABLE IF NOT EXISTS `seckill_order` (
  `order_no` BIGINT NOT NULL COMMENT '订单号(分布式唯一ID)',
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `sku_id` BIGINT NOT NULL COMMENT 'SKU ID',
  `activity_id` BIGINT NOT NULL COMMENT '活动ID',
  `price` BIGINT UNSIGNED NOT NULL COMMENT '成交价（单位：分）',
  `quantity` INT UNSIGNED NOT NULL DEFAULT 1 COMMENT '购买数量',
  `total_amount` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '总金额（单位：分）',
  `status` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '订单状态：0待支付 1已支付 2超时取消 3失败回滚 4已退款',
  `pay_time` DATETIME DEFAULT NULL COMMENT '支付完成时间',
  `cancel_reason` VARCHAR(255) DEFAULT NULL COMMENT '取消原因',
  `is_deleted` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除标志',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`order_no`),
  UNIQUE KEY `uk_user_activity` (`user_id`, `activity_id`) COMMENT '防重复下单（用户+活动唯一）',
  INDEX `idx_user_sku` (`user_id`, `sku_id`) COMMENT '按用户和SKU查询历史订单',
  INDEX `idx_activity_status` (`activity_id`, `status`) COMMENT '按活动统计订单状态',
  INDEX `idx_status_time` (`status`, `create_time`) COMMENT '按状态和创建时间查询',
  INDEX `idx_user_status` (`user_id`, `status`) COMMENT '按用户和状态查询',
  INDEX `idx_user_create_time` (`user_id`, `create_time`) COMMENT '用户订单历史查询',
  INDEX `idx_user_activity_status` (`user_id`, `activity_id`, `status`),
  INDEX `idx_sku_status_time` (`sku_id`, `status`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='秒杀订单表（防重复下单 + 支付追踪）';

-- =========================================================================================================
-- 8. 库存操作日志表 (stock_operation_log) - 幂等核心
-- =========================================================================================================
CREATE TABLE IF NOT EXISTS `stock_operation_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '日志ID',
  `biz_ref_id` VARCHAR(128) NOT NULL COMMENT '业务幂等ID（MQ消息ID或TraceID）',
  `order_no` BIGINT DEFAULT NULL COMMENT '关联订单号',
  `sku_id` BIGINT NOT NULL COMMENT 'SKU ID',
  `amount` INT NOT NULL COMMENT '库存变更数量（正数表示增加，负数表示减少）',
  `operation` TINYINT UNSIGNED NOT NULL COMMENT '操作类型：1=扣减 2=回补 3=冻结 4=解冻 5=锁定 6=释放',
  `source` TINYINT UNSIGNED NOT NULL COMMENT '来源：1=下单 2=支付成功 3=超时取消/失败 4=手动调整 5=系统补偿',
  `operator_id` BIGINT DEFAULT NULL COMMENT '操作人ID',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注信息',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_biz_ref` (`biz_ref_id`) COMMENT '保障库存日志操作幂等（基于MQ/Trace ID）',
  INDEX `idx_order_no` (`order_no`) COMMENT '按订单号查询日志',
  INDEX `idx_sku_time` (`sku_id`, `create_time`) COMMENT '按SKU and 时间查询',
  INDEX `idx_operation_time` (`operation`, `create_time`) COMMENT '按操作类型 and 时间查询',
  INDEX `idx_sku_operation_time` (`sku_id`, `operation`, `create_time`) COMMENT '按SKU、操作类型和时间查询',
  INDEX `idx_sku_operation_batch` (`sku_id`, `operation`, `create_time`),
  INDEX `idx_biz_ref_operation` (`biz_ref_id`, `operation`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='库存操作日志表（幂等性保障）';

-- =========================================================================================================
-- 9. 秒杀补偿任务表 (seckill_compensation) - 异步恢复
-- =========================================================================================================
CREATE TABLE IF NOT EXISTS `seckill_compensation` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '补偿ID',
  `order_no` BIGINT NOT NULL COMMENT '订单号',
  `sku_id` BIGINT NOT NULL COMMENT 'SKU ID',
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `compensation_type` TINYINT UNSIGNED NOT NULL COMMENT '补偿类型：1=库存回补 2=订单状态修复 3=支付状态同步',
  `status` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '状态：0待处理 1已处理 2失败 3处理中',
  `retry_count` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '已重试次数',
  `max_retry_count` INT UNSIGNED NOT NULL DEFAULT 3 COMMENT '最大重试次数',
  `next_retry_time` DATETIME DEFAULT NULL COMMENT '下次重试时间（延迟任务扫描）',
  `last_error` VARCHAR(500) DEFAULT NULL COMMENT '最近一次失败原因',
  `compensation_data` JSON COMMENT '补偿相关数据',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order` (`order_no`) COMMENT '每订单仅一条补偿记录',
  INDEX `idx_status_retry` (`status`, `next_retry_time`) COMMENT '扫描待处理/失败任务',
  INDEX `idx_compensation_type` (`compensation_type`, `status`) COMMENT '按补偿类型查询'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='秒杀补偿任务表（异步恢复机制）';

-- =========================================================================================================
-- 10. 用户秒杀资格表 (user_seckill_eligibility)
-- =========================================================================================================
CREATE TABLE IF NOT EXISTS `user_seckill_eligibility` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'ID',
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `activity_id` BIGINT NOT NULL COMMENT '活动ID',
  `eligible_count` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '剩余可参与次数',
  `total_limit` INT UNSIGNED NOT NULL COMMENT '总限制次数',
  `used_count` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '已使用次数',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_activity` (`user_id`, `activity_id`),
  INDEX `idx_activity_user` (`activity_id`, `user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户秒杀资格表';

-- =========================================================================================================
-- 11. 秒杀统计数据表 (seckill_statistics)
-- =========================================================================================================
CREATE TABLE IF NOT EXISTS `seckill_statistics` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '统计ID',
  `activity_id` BIGINT NOT NULL COMMENT '活动ID',
  `stat_date` DATE NOT NULL COMMENT '统计日期',
  `total_requests` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '总请求数',
  `success_orders` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '成功订单数',
  `failed_orders` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '失败订单数',
  `timeout_orders` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '超时订单数',
  `peak_qps` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '峰值QPS',
  `avg_response_time` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '平均响应时间(ms)',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_activity_date` (`activity_id`, `stat_date`),
  INDEX `idx_stat_date` (`stat_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='秒杀统计数据表';

-- =========================================================================================================
-- 业务数据库表结构初始化完成
-- =========================================================================================================