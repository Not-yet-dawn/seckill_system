CREATE DATABASE IF NOT EXISTS miaosha DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE miaosha;

-- 核心表1：品牌表（被引用表，需先创建）
DROP TABLE IF EXISTS `brand`;
CREATE TABLE `brand` (
  `brand_id` int NOT NULL AUTO_INCREMENT COMMENT '品牌ID',
  `brand_name` varchar(32) NOT NULL COMMENT '品牌名',
  `brand_logo` varchar(256) DEFAULT NULL COMMENT '品牌LOGO',
  PRIMARY KEY (`brand_id`),
  UNIQUE KEY `idx_brand_name` (`brand_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='品牌表';

-- 核心表2：用户表（被引用表，需先创建）
DROP TABLE IF EXISTS `user`;
CREATE TABLE `user` (
  `user_id` bigint NOT NULL COMMENT '用户ID（雪花算法）',
  `username` varchar(64) NOT NULL COMMENT '登录名',
  `password` varchar(100) NOT NULL COMMENT '加密密码',
  `phone` varchar(20) DEFAULT NULL COMMENT '手机号码',
  `register_date` datetime DEFAULT NULL COMMENT '注册时间',
  PRIMARY KEY (`user_id`),
  UNIQUE KEY `idx_username` (`username`),
  UNIQUE KEY `idx_phone` (`phone`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- 核心表3：商品SPU表（引用brand表）
DROP TABLE IF EXISTS `spu`;
CREATE TABLE `spu` (
  `spu_id` bigint NOT NULL COMMENT 'SPU ID（雪花算法）',
  `brand_id` int NOT NULL COMMENT '关联品牌ID',
  `spu_name` varchar(64) NOT NULL COMMENT 'SPU名称',
  `spu_desc` varchar(256) DEFAULT NULL COMMENT 'SPU描述',
  `main_img` varchar(256) NOT NULL COMMENT '主图URL',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '状态：0-下架，1-上架',
  PRIMARY KEY (`spu_id`),
  KEY `idx_spu_status` (`spu_id`, `status`),
  KEY `idx_brand_id` (`brand_id`),
  FOREIGN KEY (`brand_id`) REFERENCES `brand`(`brand_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品SPU表';

-- 核心表4：商品SKU表（引用SPU表）
DROP TABLE IF EXISTS `sku`;
CREATE TABLE `sku` (
  `sku_id` bigint NOT NULL COMMENT 'SKU ID（雪花算法）',
  `spu_id` bigint NOT NULL COMMENT '关联SPU ID',
  `sku_title` varchar(128) NOT NULL COMMENT 'SKU标题',
  `spec_json` varchar(512) NOT NULL COMMENT '规格JSON',
  `origin_price` decimal(10,2) NOT NULL COMMENT '原价',
  `stock_count` int NOT NULL DEFAULT 0 COMMENT '总库存',
  `sku_img` varchar(256) NOT NULL COMMENT 'SKU图片',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '状态：0-下架，1-上架',
  PRIMARY KEY (`sku_id`),
  KEY `idx_spu_id` (`spu_id`),
  FOREIGN KEY (`spu_id`) REFERENCES `spu`(`spu_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品SKU表';

-- 核心表5：秒杀活动表（引用SPU表）
DROP TABLE IF EXISTS `seckill_activity`;
CREATE TABLE `seckill_activity` (
  `seckill_id` bigint NOT NULL COMMENT '秒杀活动ID（雪花算法）',
  `spu_id` bigint NOT NULL COMMENT '关联SPU ID',
  `activity_name` varchar(64) NOT NULL COMMENT '活动名称',
  `start_time` datetime NOT NULL COMMENT '开始时间',
  `end_time` datetime NOT NULL COMMENT '结束时间',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '状态：0-未开始，1-进行中，2-已结束',
  PRIMARY KEY (`seckill_id`),
  KEY `idx_spu_time` (`spu_id`, `start_time`, `end_time`),
  FOREIGN KEY (`spu_id`) REFERENCES `spu`(`spu_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='秒杀活动表';

-- 核心表6：秒杀SKU表（引用秒杀活动表和SKU表）
DROP TABLE IF EXISTS `seckill_sku`;
CREATE TABLE `seckill_sku` (
  `seckill_sku_id` bigint NOT NULL COMMENT '秒杀SKU ID（雪花算法）',
  `seckill_id` bigint NOT NULL COMMENT '关联秒杀活动ID',
  `sku_id` bigint NOT NULL COMMENT '关联SKU ID',
  `seckill_price` decimal(10,2) NOT NULL COMMENT '秒杀价',
  `seckill_stock` int NOT NULL COMMENT '秒杀库存',
  `version` bigint NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`seckill_sku_id`),
  UNIQUE KEY `idx_seckill_sku` (`seckill_id`, `sku_id`),
  KEY `idx_sku_id` (`sku_id`),
  FOREIGN KEY (`seckill_id`) REFERENCES `seckill_activity`(`seckill_id`),
  FOREIGN KEY (`sku_id`) REFERENCES `sku`(`sku_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='秒杀SKU表';

-- 核心表7：秒杀预订单表（引用秒杀SKU表和用户表）
DROP TABLE IF EXISTS `seckill_pre_order`;
CREATE TABLE `seckill_pre_order` (
  `pre_order_id` bigint NOT NULL COMMENT '预订单ID（雪花算法）',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `seckill_sku_id` bigint NOT NULL COMMENT '秒杀SKU ID',
  `expire_time` datetime NOT NULL COMMENT '过期时间',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '状态：0-未支付，1-已支付，2-已失效',
  PRIMARY KEY (`pre_order_id`),
  UNIQUE KEY `idx_user_seckill_sku` (`user_id`, `seckill_sku_id`),
  KEY `idx_expire_status` (`expire_time`, `status`),
  FOREIGN KEY (`user_id`) REFERENCES `user`(`user_id`),
  FOREIGN KEY (`seckill_sku_id`) REFERENCES `seckill_sku`(`seckill_sku_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='秒杀预订单表';

-- 核心表8：正式订单表（引用秒杀预订单表、用户表、SKU表和秒杀SKU表）
DROP TABLE IF EXISTS `order`;
CREATE TABLE `order` (
  `order_id` bigint NOT NULL COMMENT '订单ID（雪花算法）',
  `pre_order_id` bigint NOT NULL COMMENT '预订单ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `sku_id` bigint NOT NULL COMMENT 'SKU ID',
  `seckill_sku_id` bigint NOT NULL COMMENT '秒杀SKU ID',
  `spec_json` varchar(512) NOT NULL COMMENT '规格JSON',
  `seckill_price` decimal(10,2) NOT NULL COMMENT '秒杀价',
  `pay_time` datetime DEFAULT NULL COMMENT '支付时间',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '状态：1-待发货，2-已发货，3-已完成',
  PRIMARY KEY (`order_id`),
  KEY `idx_user_order` (`user_id`, `order_id`),
  FOREIGN KEY (`pre_order_id`) REFERENCES `seckill_pre_order`(`pre_order_id`),
  FOREIGN KEY (`user_id`) REFERENCES `user`(`user_id`),
  FOREIGN KEY (`sku_id`) REFERENCES `sku`(`sku_id`),
  FOREIGN KEY (`seckill_sku_id`) REFERENCES `seckill_sku`(`seckill_sku_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='正式订单表';

-- ==================== 完善的测试数据 ====================
-- 品牌数据
INSERT INTO `brand` (`brand_id`, `brand_name`, `brand_logo`) VALUES 
(1, '华为', 'https://cdn.example.com/brands/huawei-logo.jpg'),
(2, '苹果', 'https://cdn.example.com/brands/apple-logo.jpg'),
(3, '小米', 'https://cdn.example.com/brands/mi-logo.jpg'),
(4, '三星', 'https://cdn.example.com/brands/samsung-logo.jpg'),
(5, 'OPPO', 'https://cdn.example.com/brands/oppo-logo.jpg'),
(6, 'vivo', 'https://cdn.example.com/brands/vivo-logo.jpg'),
(7, '荣耀', 'https://cdn.example.com/brands/honor-logo.jpg'),
(8, '一加', 'https://cdn.example.com/brands/oneplus-logo.jpg');

-- 用户数据（密码都是123456的BCrypt加密）
INSERT INTO `user` (`user_id`, `username`, `password`, `phone`, `register_date`) VALUES 
(1001, 'zhangsan', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBaUKk7h.T0mUO', '13800138001', '2024-01-01 10:00:00'),
(1002, 'lisi', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBaUKk7h.T0mUO', '13800138002', '2024-01-02 11:00:00'),
(1003, 'wangwu', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBaUKk7h.T0mUO', '13800138003', '2024-01-03 14:20:00'),
(1004, 'zhaoliu', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBaUKk7h.T0mUO', '13800138004', '2024-01-04 09:15:00'),
(1005, 'qianqi', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBaUKk7h.T0mUO', '13800138005', '2024-01-05 16:30:00'),
(1006, 'sunba', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBaUKk7h.T0mUO', '13800138006', '2024-01-06 13:45:00');

-- SPU商品数据
INSERT INTO `spu` (`spu_id`, `brand_id`, `spu_name`, `spu_desc`, `main_img`, `status`) VALUES 
(4001, 1, '华为Mate 60 Pro', '华为Mate 60 Pro 5G智能手机，超可靠玄武架构，卫星通话功能', 'https://cdn.example.com/spus/mate60-pro-main.jpg', 1),
(4002, 2, 'iPhone 15 Pro', 'iPhone 15 Pro 钛金属设计，A17 Pro芯片，专业级摄影', 'https://cdn.example.com/spus/iphone15-pro-main.jpg', 1),
(4003, 3, '小米14 Ultra', '小米14 Ultra 徕卡光学镜头，专业摄影体验，骁龙8 Gen3', 'https://cdn.example.com/spus/mi14-ultra-main.jpg', 1),
(4004, 4, '三星Galaxy S24', '三星Galaxy S24 AI手机，超视觉夜拍，智能生态互联', 'https://cdn.example.com/spus/galaxy-s24-main.jpg', 1),
(4005, 5, 'OPPO Find X7', 'OPPO Find X7 超光影影像，哈苏联合研发，天玑9300', 'https://cdn.example.com/spus/oppo-findx7-main.jpg', 1),
(4006, 6, 'vivo X100 Pro', 'vivo X100 Pro 蔡司影像，自研芯片V3，人像摄影大师', 'https://cdn.example.com/spus/vivo-x100-pro-main.jpg', 0),
(4007, 7, '荣耀Magic6', '荣耀Magic6 青海湖电池，鸿燕卫星通信，折叠屏旗舰', 'https://cdn.example.com/spus/honor-magic6-main.jpg', 1),
(4008, 8, '一加12', '一加12 东方屏，哈苏影像，高性能游戏旗舰', 'https://cdn.example.com/spus/oneplus-12-main.jpg', 1);

-- SKU数据（补充缺失的SKU）
INSERT INTO `sku` (`sku_id`, `spu_id`, `sku_title`, `spec_json`, `origin_price`, `stock_count`, `sku_img`, `status`) VALUES 
-- 华为Mate 60 Pro SKU
(7001, 4001, '华为Mate 60 Pro 12GB+256GB 雅川青', '{"内存":"12GB+256GB","颜色":"雅川青"}', 6999.00, 1000, 'https://cdn.example.com/skus/mate60-12-256-green.jpg', 1),
(7002, 4001, '华为Mate 60 Pro 12GB+512GB 白沙银', '{"内存":"12GB+512GB","颜色":"白沙银"}', 7999.00, 800, 'https://cdn.example.com/skus/mate60-12-512-silver.jpg', 1),
(7003, 4001, '华为Mate 60 Pro 12GB+1TB 南糯紫', '{"内存":"12GB+1TB","颜色":"南糯紫"}', 8999.00, 500, 'https://cdn.example.com/skus/mate60-12-1t-purple.jpg', 1),
-- iPhone 15 Pro SKU
(7004, 4002, 'iPhone 15 Pro 128GB 原色钛金属', '{"存储容量":"128GB","颜色":"原色钛金属"}', 7999.00, 800, 'https://cdn.example.com/skus/iphone15-128-titanium.jpg', 1),
(7005, 4002, 'iPhone 15 Pro 256GB 蓝色钛金属', '{"存储容量":"256GB","颜色":"蓝色钛金属"}', 8999.00, 600, 'https://cdn.example.com/skus/iphone15-256-blue.jpg', 1),
(7006, 4002, 'iPhone 15 Pro 512GB 白色钛金属', '{"存储容量":"512GB","颜色":"白色钛金属"}', 10999.00, 400, 'https://cdn.example.com/skus/iphone15-512-white.jpg', 1),
-- 小米14 Ultra SKU
(7007, 4003, '小米14 Ultra 12GB+256GB 黑色', '{"内存":"12GB+256GB","颜色":"黑色"}', 6499.00, 1200, 'https://cdn.example.com/skus/mi14-ultra-12-256-black.jpg', 1),
(7008, 4003, '小米14 Ultra 16GB+512GB 白色', '{"内存":"16GB+512GB","颜色":"白色"}', 6999.00, 900, 'https://cdn.example.com/skus/mi14-ultra-16-512-white.jpg', 1),
(7009, 4003, '小米14 Ultra 16GB+1TB 龙晶蓝', '{"内存":"16GB+1TB","颜色":"龙晶蓝"}', 7999.00, 600, 'https://cdn.example.com/skus/mi14-ultra-16-1t-blue.jpg', 1),
-- 三星Galaxy S24 SKU
(7010, 4004, '三星Galaxy S24 8GB+256GB 水墨黑', '{"内存":"8GB+256GB","颜色":"水墨黑"}', 4999.00, 1500, 'https://cdn.example.com/skus/s24-8-256-black.jpg', 1),
(7011, 4004, '三星Galaxy S24 12GB+512GB 浅珀黄', '{"内存":"12GB+512GB","颜色":"浅珀黄"}', 5999.00, 1000, 'https://cdn.example.com/skus/s24-12-512-yellow.jpg', 1),
-- OPPO Find X7 SKU
(7012, 4005, 'OPPO Find X7 12GB+256GB 星空黑', '{"内存":"12GB+256GB","颜色":"星空黑"}', 3999.00, 2000, 'https://cdn.example.com/skus/findx7-12-256-black.jpg', 1),
(7013, 4005, 'OPPO Find X7 16GB+512GB 松影墨韵', '{"内存":"16GB+512GB","颜色":"松影墨韵"}', 4499.00, 1500, 'https://cdn.example.com/skus/findx7-16-512-green.jpg', 1),
-- vivo X100 Pro SKU（下架）
(7014, 4006, 'vivo X100 Pro 12GB+256GB 辰夜黑', '{"内存":"12GB+256GB","颜色":"辰夜黑"}', 4999.00, 0, 'https://cdn.example.com/skus/x100pro-12-256-black.jpg', 0),
-- 荣耀Magic6 SKU（新增）
(7015, 4007, '荣耀Magic6 12GB+256GB 祁连雪', '{"内存":"12GB+256GB","颜色":"祁连雪"}', 4999.00, 800, 'https://cdn.example.com/skus/magic6-12-256-white.jpg', 1),
-- 一加12 SKU（新增）
(7016, 4008, '一加12 12GB+256GB 留白', '{"内存":"12GB+256GB","颜色":"留白"}', 4299.00, 1000, 'https://cdn.example.com/skus/oneplus12-12-256-white.jpg', 1);

-- 秒杀活动
INSERT INTO `seckill_activity` (`seckill_id`, `spu_id`, `activity_name`, `start_time`, `end_time`, `status`) VALUES 
-- 已结束的活动
(8001, 4001, '华为Mate 60 Pro元旦特惠', '2024-01-01 10:00:00', '2024-01-01 12:00:00', 2),
(8002, 4003, '小米14 Ultra新年大促', '2024-01-15 14:00:00', '2024-01-15 16:00:00', 2),
(8003, 4004, '三星Galaxy S24首发秒杀', '2024-01-10 09:00:00', '2024-01-10 11:00:00', 2),
-- 进行中的活动
(8004, 4002, 'iPhone 15 Pro春节特惠', '2024-01-20 09:00:00', '2024-01-20 18:00:00', 1),
(8005, 4005, 'OPPO Find X7限时闪购', '2024-01-20 14:00:00', '2024-01-20 15:00:00', 1),
(8006, 4007, '荣耀Magic6新品体验', '2024-01-20 16:00:00', '2024-01-20 17:00:00', 1),
-- 未开始的活动
(8007, 4001, '华为Mate 60 Pro元宵秒杀', '2024-02-24 20:00:00', '2024-02-24 22:00:00', 0),
(8008, 4003, '小米14 Ultra情人节特惠', '2024-02-14 00:00:00', '2024-02-14 23:59:59', 0),
(8009, 4008, '一加12开学季促销', '2024-02-28 10:00:00', '2024-02-28 12:00:00', 0);

-- 秒杀SKU库存（修复所有引用）
INSERT INTO `seckill_sku` (`seckill_sku_id`, `seckill_id`, `sku_id`, `seckill_price`, `seckill_stock`, `version`) VALUES 
-- 已结束活动的SKU
(9001, 8001, 7001, 5999.00, 0, 150),
(9002, 8001, 7002, 6999.00, 0, 120),
(9003, 8002, 7007, 5499.00, 0, 200),
(9004, 8002, 7008, 5999.00, 0, 180),
(9005, 8003, 7010, 3999.00, 0, 160),
-- 进行中活动的SKU
(9006, 8004, 7004, 6999.00, 50, 45),
(9007, 8004, 7005, 7999.00, 30, 25),
(9008, 8004, 7006, 9999.00, 20, 15),
(9009, 8005, 7012, 3499.00, 100, 60),
(9010, 8005, 7013, 3999.00, 80, 40),
(9011, 8006, 7015, 5999.00, 40, 30),
-- 未开始活动的SKU
(9012, 8007, 7001, 6299.00, 100, 0),
(9013, 8007, 7002, 7299.00, 80, 0),
(9014, 8008, 7007, 5999.00, 150, 0),
(9015, 8008, 7008, 6499.00, 120, 0),
(9016, 8009, 7016, 4299.00, 200, 0);

-- 秒杀预订单（确保所有seckill_sku_id都存在）
INSERT INTO `seckill_pre_order` (`pre_order_id`, `user_id`, `seckill_sku_id`, `expire_time`, `status`) VALUES 
-- 已支付的预订单
(12001, 1001, 9001, '2024-01-01 10:15:00', 1),
(12002, 1002, 9001, '2024-01-01 10:08:00', 1),
(12003, 1003, 9002, '2024-01-01 10:20:00', 1),
(12004, 1004, 9003, '2024-01-15 14:15:00', 1),
(12005, 1005, 9004, '2024-01-15 14:30:00', 1),
-- 已失效的预订单
(12006, 1006, 9001, '2024-01-01 10:18:00', 2),
(12007, 1002, 9003, '2024-01-15 14:25:00', 2),
(12008, 1003, 9005, '2024-01-10 09:20:00', 2),
-- 进行中活动的未支付订单
(12009, 1001, 9006, '2024-01-20 09:15:00', 0),
(12010, 1002, 9007, '2024-01-20 09:30:00', 0),
(12011, 1003, 9008, '2024-01-20 10:00:00', 0),
(12012, 1004, 9009, '2024-01-20 14:15:00', 0),
(12013, 1005, 9010, '2024-01-20 14:20:00', 0),
(12014, 1006, 9011, '2024-01-20 16:15:00', 0);

-- 正式订单（确保所有外键引用都存在）
INSERT INTO `order` (`order_id`, `pre_order_id`, `user_id`, `sku_id`, `seckill_sku_id`, `spec_json`, `seckill_price`, `pay_time`, `status`) VALUES 
-- 已完成的订单
(13001, 12001, 1001, 7001, 9001, '{"内存":"12GB+256GB","颜色":"雅川青"}', 5999.00, '2024-01-01 10:05:00', 3),
(13002, 12002, 1002, 7001, 9001, '{"内存":"12GB+256GB","颜色":"雅川青"}', 5999.00, '2024-01-01 10:03:00', 3),
(13003, 12003, 1003, 7002, 9002, '{"内存":"12GB+512GB","颜色":"白沙银"}', 6999.00, '2024-01-01 10:12:00', 3),
(13004, 12004, 1004, 7007, 9003, '{"内存":"12GB+256GB","颜色":"黑色"}', 5499.00, '2024-01-15 14:08:00', 3),
(13005, 12005, 1005, 7008, 9004, '{"内存":"16GB+512GB","颜色":"白色"}', 5999.00, '2024-01-15 14:25:00', 3),
-- 已发货的订单
(13006, 12009, 1001, 7004, 9006, '{"存储容量":"128GB","颜色":"原色钛金属"}', 6999.00, '2024-01-20 09:08:00', 2),
(13007, 12010, 1002, 7005, 9007, '{"存储容量":"256GB","颜色":"蓝色钛金属"}', 7999.00, '2024-01-20 09:25:00', 2),
-- 待发货的订单
(13008, 12011, 1003, 7006, 9008, '{"存储容量":"512GB","颜色":"白色钛金属"}', 9999.00, '2024-01-20 09:55:00', 1),
(13009, 12012, 1004, 7012, 9009, '{"内存":"12GB+256GB","颜色":"星空黑"}', 3499.00, '2024-01-20 14:10:00', 1),
(13010, 12013, 1005, 7013, 9010, '{"内存":"16GB+512GB","颜色":"松影墨韵"}', 3999.00, '2024-01-20 14:15:00', 1),
(13011, 12014, 1006, 7015, 9011, '{"内存":"12GB+256GB","颜色":"祁连雪"}', 5999.00, '2024-01-20 16:10:00', 1);