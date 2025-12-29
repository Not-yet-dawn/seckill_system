-- =========================================================================================================
-- 秒杀系统性能优化索引脚本
-- =========================================================================================================
USE `seckill_system`;

-- 1. 订单表优化
-- 增加针对状态和创建时间的复合索引，用于清理过期订单和统计
ALTER TABLE `seckill_order` ADD INDEX `idx_status_create_time` (`status`, `create_time`);
-- 增加针对用户、活动、状态的复合索引，优化查询用户在某个活动中的订单状态
ALTER TABLE `seckill_order` ADD INDEX `idx_user_activity_status` (`user_id`, `activity_id`, `status`);

-- 2. 库存表优化
-- 已经在主键上，无需额外索引

-- 3. 库存日志表优化
-- 增加针对 SKU 和创建时间的复合索引，优化库存流水查询
ALTER TABLE `stock_operation_log` ADD INDEX `idx_sku_create_time` (`sku_id`, `create_time`);
-- 增加针对订单号的索引
ALTER TABLE `stock_operation_log` ADD INDEX `idx_order_no` (`order_no`);

-- 4. 秒杀活动表优化
-- 增加针对状态和开始时间的复合索引，优化预热扫描
ALTER TABLE `seckill_activity` ADD INDEX `idx_status_start_time` (`status`, `start_time`);
