-- =========================================================================================================
-- 秒杀系统全量初始化数据脚本 (优化版 - 包含丰富元数据、ID相邻 & 库存扩容)
-- 包含：商品分类、SPU、SKU、库存初始化、秒杀活动
-- 执行顺序：第3步
-- =========================================================================================================
SET NAMES utf8mb4;
SET CHARACTER SET utf8mb4;
USE seckill_system;

-- 清理旧数据，保证重新初始化
SET FOREIGN_KEY_CHECKS = 0;
TRUNCATE TABLE `category`;
TRUNCATE TABLE `spu`;
TRUNCATE TABLE `sku`;
TRUNCATE TABLE `stock`;
TRUNCATE TABLE `seckill_activity`;
SET FOREIGN_KEY_CHECKS = 1;

-- ---------------------------------------------------------
-- 1. 商品分类数据 (补充更多分类，填充icon_url字段)
-- ---------------------------------------------------------
-- 一级分类 (ID: 1-10)
INSERT IGNORE INTO `category` (id, parent_id, name, level, sort_order, status, icon_url) VALUES 
(1, 0, '家用电器', 1, 1, 1, 'https://picsum.photos/64/64?random=1'),
(2, 0, '手机数码', 1, 2, 1, 'https://picsum.photos/64/64?random=2'),
(3, 0, '电脑办公', 1, 3, 1, 'https://picsum.photos/64/64?random=3'),
(4, 0, '男装女装', 1, 4, 1, 'https://picsum.photos/64/64?random=4'),
(5, 0, '美妆个护', 1, 5, 1, 'https://picsum.photos/64/64?random=5'),
(6, 0, '食品生鲜', 1, 6, 1, 'https://picsum.photos/64/64?random=6'),
(7, 0, '运动户外', 1, 7, 1, 'https://picsum.photos/64/64?random=7'),
(8, 0, '家居家纺', 1, 8, 1, 'https://picsum.photos/64/64?random=8'),
(9, 0, '母婴用品', 1, 9, 1, 'https://picsum.photos/64/64?random=9');

-- 二级分类 (ID: 101-199)
INSERT IGNORE INTO `category` (id, parent_id, name, level, sort_order, status, icon_url) VALUES 
(101, 1, '厨房电器', 2, 1, 1, 'https://picsum.photos/64/64?random=101'),
(102, 1, '生活电器', 2, 2, 1, 'https://picsum.photos/64/64?random=102'),
(103, 1, '大家电', 2, 3, 1, 'https://picsum.photos/64/64?random=103'),
(201, 2, '智能手机', 2, 1, 1, 'https://picsum.photos/64/64?random=201'),
(202, 2, '数码配件', 2, 2, 1, 'https://picsum.photos/64/64?random=202'),
(203, 2, '相机影像', 2, 3, 1, 'https://picsum.photos/64/64?random=203'),
(301, 3, '笔记本', 2, 1, 1, 'https://picsum.photos/64/64?random=301'),
(302, 3, '台式机', 2, 2, 1, 'https://picsum.photos/64/64?random=302'),
(303, 3, '办公耗材', 2, 3, 1, 'https://picsum.photos/64/64?random=303'),
(401, 4, '精选男装', 2, 1, 1, 'https://picsum.photos/64/64?random=401'),
(402, 4, '潮流女装', 2, 2, 1, 'https://picsum.photos/64/64?random=402'),
(601, 6, '休闲零食', 2, 1, 1, 'https://picsum.photos/64/64?random=601'),
(602, 6, '生鲜果蔬', 2, 2, 1, 'https://picsum.photos/64/64?random=602'),
(701, 7, '户外装备', 2, 1, 1, 'https://picsum.photos/64/64?random=701'),
(702, 7, '运动服饰', 2, 2, 1, 'https://picsum.photos/64/64?random=702'),
(801, 8, '床上用品', 2, 1, 1, 'https://picsum.photos/64/64?random=801'),
(901, 9, '婴儿奶粉', 2, 1, 1, 'https://picsum.photos/64/64?random=901');

-- 三级分类 (ID: 1001-1999)
INSERT IGNORE INTO `category` (id, parent_id, name, level, sort_order, status, icon_url) VALUES 
(1001, 101, '电饭煲', 3, 1, 1, 'https://picsum.photos/64/64?random=1001'),
(1002, 101, '微波炉', 3, 2, 1, 'https://picsum.photos/64/64?random=1002'),
(1003, 102, '吸尘器', 3, 1, 1, 'https://picsum.photos/64/64?random=1003'),
(1004, 103, '冰箱', 3, 1, 1, 'https://picsum.photos/64/64?random=1004'),
(2001, 201, '5G手机', 3, 1, 1, 'https://picsum.photos/64/64?random=2001'),
(2002, 201, '折叠屏', 3, 2, 1, 'https://picsum.photos/64/64?random=2002'),
(2003, 203, '微单相机', 3, 1, 1, 'https://picsum.photos/64/64?random=2003'),
(3001, 301, '轻薄本', 3, 1, 1, 'https://picsum.photos/64/64?random=3001'),
(3002, 301, '游戏本', 3, 2, 1, 'https://picsum.photos/64/64?random=3002'),
(4001, 401, 'T恤', 3, 1, 1, 'https://picsum.photos/64/64?random=4001'),
(4002, 402, '连衣裙', 3, 1, 1, 'https://picsum.photos/64/64?random=4002'),
(6001, 601, '巧克力', 3, 1, 1, 'https://picsum.photos/64/64?random=6001'),
(6002, 602, '车厘子', 3, 1, 1, 'https://picsum.photos/64/64?random=6002'),
(7001, 701, '登山包', 3, 1, 1, 'https://picsum.photos/64/64?random=7001'),
(8001, 801, '四件套', 3, 1, 1, 'https://picsum.photos/64/64?random=8001'),
(9001, 901, '进口奶粉', 3, 1, 1, 'https://picsum.photos/64/64?random=9001');

-- ---------------------------------------------------------
-- 2. SPU 数据 (丰富元数据，ID相邻)
-- ---------------------------------------------------------
INSERT INTO `spu` (id, name, category_id, brand, cover_image_url, banner_image_urls, description, detail_html, status) VALUES 
(10001, 'iPhone 15 Pro', 2001, 'Apple', 'https://picsum.photos/400/400?random=1', 
 '["https://picsum.photos/800/400?random=101", "https://picsum.photos/800/400?random=102", "https://picsum.photos/800/400?random=103"]',
 '钛金属设计，A17仿生芯片，超视网膜XDR显示屏，专业级摄像头系统，支持USB-C高速传输',
 '<div class="spu-detail"><h3>iPhone 15 Pro 核心卖点</h3><ul><li>钛金属边框，轻盈坚固</li><li>A17 Pro芯片，游戏性能拉满</li><li>4800万像素主摄，支持2400W模式</li><li>全天候显示，续航提升</li></ul></div>',
 1),
(10002, '小米14 Pro', 2001, '小米', 'https://picsum.photos/400/400?random=2',
 '["https://picsum.photos/800/400?random=201", "https://picsum.photos/800/400?random=202", "https://picsum.photos/800/400?random=203"]',
 '徕卡光学 Summilux 镜头，骁龙8 Gen3处理器，2K OLED直屏，大电池长续航',
 '<div class="spu-detail"><h3>小米14 Pro 核心卖点</h3><ul><li>徕卡Summilux镜头，夜景表现出色</li><li>骁龙8 Gen3，性能旗舰</li><li>2K 120Hz直屏，视觉舒适</li><li>5000mAh大电池，67W快充</li></ul></div>',
 1),
(10003, '华为 Mate 60 Pro', 2001, '华为', 'https://picsum.photos/400/400?random=3',
 '["https://picsum.photos/800/400?random=301", "https://picsum.photos/800/400?random=302", "https://picsum.photos/800/400?random=303"]',
 '卫星通话，玄武架构，麒麟芯片，超光变Xmage影像，鸿蒙OS 4.0',
 '<div class="spu-detail"><h3>华为 Mate 60 Pro 核心卖点</h3><ul><li>支持双向卫星通话，无信号也能联系</li><li>玄武架构，抗摔耐用</li><li>Xmage超光变影像，随手出大片</li><li>鸿蒙OS 4.0，流畅安全</li></ul></div>',
 1),
(10004, 'MacBook Air M3', 3001, 'Apple', 'https://picsum.photos/400/400?random=4',
 '["https://picsum.photos/800/400?random=401", "https://picsum.photos/800/400?random=402", "https://picsum.photos/800/400?random=403"]',
 '轻薄强劲，M3芯片新高度，全天候续航，视网膜显示屏，无风扇设计',
 '<div class="spu-detail"><h3>MacBook Air M3 核心卖点</h3><ul><li>M3芯片，性能提升30%</li><li>仅1.15kg，极致轻薄</li><li>18小时续航，满足全天办公</li><li>视网膜显示屏，色彩精准</li></ul></div>',
 1),
(10005, '费列罗礼盒', 6001, '费列罗', 'https://picsum.photos/400/400?random=5',
 '["https://picsum.photos/800/400?random=501", "https://picsum.photos/800/400?random=502", "https://picsum.photos/800/400?random=503"]',
 '金莎巧克力，节日首选，独立包装，口感丝滑，适合送礼、自享',
 '<div class="spu-detail"><h3>费列罗礼盒 核心卖点</h3><ul><li>进口巧克力，品质保障</li><li>金箔包装，高端大气</li><li>榛果夹心，口感丰富</li><li>30粒礼盒装，适合节日赠送</li></ul></div>',
 1),
(10006, '美的IH电饭煲', 1001, '美的', 'https://picsum.photos/400/400?random=6',
 '["https://picsum.photos/800/400?random=601", "https://picsum.photos/800/400?random=602", "https://picsum.photos/800/400?random=603"]',
 '智能预约，IH大火力，不粘内胆，多功能烹饪，4L大容量满足家庭需求',
 '<div class="spu-detail"><h3>美的IH电饭煲 核心卖点</h3><ul><li>IH电磁加热，米饭更香糯</li><li>24小时智能预约，省心便捷</li><li>不粘内胆，易清洗</li><li>4L容量，适合3-5人家庭</li></ul></div>',
 1),
(10007, '大疆Mini 4 Pro', 2003, '大疆', 'https://picsum.photos/400/400?random=7',
 '["https://picsum.photos/800/400?random=701", "https://picsum.photos/800/400?random=702", "https://picsum.photos/800/400?random=703"]',
 '迷你便携，4K高清航拍，智能避障，长续航，新手友好',
 '<div class="spu-detail"><h3>大疆Mini 4 Pro 核心卖点</h3><ul><li>仅249g，无需报备</li><li>4K/60fps高清视频，画质出色</li><li>全向智能避障，飞行安全</li><li>34分钟续航，满足航拍需求</li></ul></div>',
 1),
(10008, '水星家纺四件套', 8001, '水星', 'https://picsum.photos/400/400?random=8',
 '["https://picsum.photos/800/400?random=801", "https://picsum.photos/800/400?random=802", "https://picsum.photos/800/400?random=803"]',
 '纯棉材质，亲肤透气，活性印染，不易掉色，适合1.8m床',
 '<div class="spu-detail"><h3>水星家纺四件套 核心卖点</h3><ul><li>100%纯棉，亲肤透气</li><li>活性印染，色彩鲜艳不褪色</li><li>精梳工艺，不易起球</li><li>简约设计，百搭家居风格</li></ul></div>',
 1);

-- ---------------------------------------------------------
-- 3. SKU 数据 (丰富元数据，ID相邻)
-- ---------------------------------------------------------
INSERT INTO `sku` (id, spu_id, sku_name, spec_json, origin_price, img_url, album_image_urls, status, weight, volume) VALUES 
(20001, 10001, 'iPhone 15 Pro 256GB 原色', '{"颜色": "原色", "容量": "256GB"}', 899900,
 'https://picsum.photos/200/200?random=2001',
 '["https://picsum.photos/400/400?random=20011", "https://picsum.photos/400/400?random=20012", "https://picsum.photos/400/400?random=20013"]',
 1, 0.21, 0.0015),
(20002, 10001, 'iPhone 15 Pro 512GB 蓝色', '{"颜色": "蓝色", "容量": "512GB"}', 1099900,
 'https://picsum.photos/200/200?random=2002',
 '["https://picsum.photos/400/400?random=20021", "https://picsum.photos/400/400?random=20022", "https://picsum.photos/400/400?random=20023"]',
 1, 0.21, 0.0015),
(20003, 10002, '小米14 Pro 12GB+256GB 黑色', '{"颜色": "黑色", "配置": "12GB+256GB"}', 499900,
 'https://picsum.photos/200/200?random=2003',
 '["https://picsum.photos/400/400?random=20031", "https://picsum.photos/400/400?random=20032", "https://picsum.photos/400/400?random=20033"]',
 1, 0.22, 0.0016),
(20004, 10003, '华为 Mate 60 Pro 12GB+512GB 雅川青', '{"颜色": "雅川青", "配置": "12GB+512GB"}', 699900,
 'https://picsum.photos/200/200?random=2004',
 '["https://picsum.photos/400/400?random=20041", "https://picsum.photos/400/400?random=20042", "https://picsum.photos/400/400?random=20043"]',
 1, 0.24, 0.0017),
(20005, 10005, '费列罗30粒礼盒装', '{"规格": "30粒"}', 10900,
 'https://picsum.photos/200/200?random=2005',
 '["https://picsum.photos/400/400?random=20051", "https://picsum.photos/400/400?random=20052", "https://picsum.photos/400/400?random=20053"]',
 1, 0.5, 0.002),
(20006, 10006, '美的4L智能电饭煲', '{"容量": "4L"}', 39900,
 'https://picsum.photos/200/200?random=2006',
 '["https://picsum.photos/400/400?random=20061", "https://picsum.photos/400/400?random=20062", "https://picsum.photos/400/400?random=20063"]',
 1, 3.2, 0.015),
(20007, 10007, '大疆Mini 4 Pro 标准版', '{"配置": "标准版（不含遥控器）"}', 399900,
 'https://picsum.photos/200/200?random=2007',
 '["https://picsum.photos/400/400?random=20071", "https://picsum.photos/400/400?random=20072", "https://picsum.photos/400/400?random=20073"]',
 1, 0.3, 0.008),
(20008, 10008, '水星家纺四件套 1.8m 灰色', '{"尺寸": "1.8m床", "颜色": "灰色"}', 29900,
 'https://picsum.photos/200/200?random=2008',
 '["https://picsum.photos/400/400?random=20081", "https://picsum.photos/400/400?random=20082", "https://picsum.photos/400/400?random=20083"]',
 1, 1.2, 0.02);

-- ---------------------------------------------------------
-- 4. 秒杀活动数据 (将所有真实商品配置为秒杀商品)
-- ---------------------------------------------------------
INSERT INTO `seckill_activity` (id, sku_id, name, seckill_price, total_stock, start_time, end_time, status, limit_per_user, max_concurrent) VALUES 
(5001, 20001, 'iPhone 15 Pro 秒杀', 799900, 1000, '2025-12-01 00:00:00', '2026-01-01 00:00:00', 1, 1, 2000),
(5002, 20003, '小米14 Pro 限量秒杀', 399900, 2000, '2025-12-01 00:00:00', '2026-01-01 00:00:00', 1, 1, 3000),
(5003, 20004, '华为 Mate 60 Pro 争夺战', 599900, 1500, '2025-12-01 00:00:00', '2026-01-01 00:00:00', 1, 1, 2500),
(5004, 20005, '费列罗巧克力大促', 6900, 5000, '2025-12-01 00:00:00', '2026-01-01 00:00:00', 1, 5, 5000),
(5005, 20006, '美的电饭煲限时秒', 19900, 3000, '2025-12-01 00:00:00', '2026-01-01 00:00:00', 1, 2, 4000),
(5006, 20007, '大疆Mini 4 Pro 航拍秒杀', 299900, 800, '2025-12-01 00:00:00', '2026-01-01 00:00:00', 1, 1, 1500),
(5007, 20008, '水星家纺四件套秒杀', 19900, 2000, '2025-12-01 00:00:00', '2026-01-01 00:00:00', 1, 1, 2000),
(5008, 20002, 'iPhone 15 Pro 512GB 爆砍价', 999900, 500, '2025-12-01 00:00:00', '2026-01-01 00:00:00', 1, 1, 1000);

-- ---------------------------------------------------------
-- 5. 库存表初始化 (显式插入，确保各表数据独立)
-- ---------------------------------------------------------
INSERT INTO `stock` (sku_id, total, available, frozen, locked, version) VALUES
(20001, 1000, 1000, 0, 0, 0),
(20002, 500, 500, 0, 0, 0),
(20003, 2000, 2000, 0, 0, 0),
(20004, 1500, 1500, 0, 0, 0),
(20005, 5000, 5000, 0, 0, 0),
(20006, 3000, 3000, 0, 0, 0),
(20007, 800, 800, 0, 0, 0),
(20008, 2000, 2000, 0, 0, 0);
