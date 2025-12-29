-- 高性能原子性：幂等检查 + 限购检查 + 库存扣减 + 订单映射记录
-- KEYS[1]: stockKey (seckill:stock:sku:{skuId})
-- KEYS[2]: limitKey (seckill:limit:{userId}:{activityId})
-- KEYS[3]: mappingKey (seckill:user:order:{userId}:{skuId})
-- ARGV[1]: quantity
-- ARGV[2]: limitTTL
-- ARGV[3]: orderNo
-- ARGV[4]: orderJson
-- ARGV[5]: userId
-- ARGV[6]: timestamp

local stockKey = KEYS[1]
local limitKey = KEYS[2]
local mappingKey = KEYS[3]
local quantity = tonumber(ARGV[1])
local limitTTL = tonumber(ARGV[2])
local orderNo = ARGV[3]
local orderJson = ARGV[4]
local userId = ARGV[5]
local timestamp = ARGV[6]

-- 参数校验优化：快速失败
if not quantity or quantity <= 0 then
    return -3
end

-- 1. 幂等检查 + 限购检查合并（减少一次 Redis 调用）
local existingOrder = redis.call('GET', mappingKey)
if existingOrder then
    return -4 -- 重复下单
end

local hasLimit = redis.call('EXISTS', limitKey)
if hasLimit == 1 then
    return -2 -- 用户已经购买过
end

-- 2. 库存预检查 + 扣减合并为原子操作
local currentStock = tonumber(redis.call('GET', stockKey) or 0)
if currentStock < quantity then
    return -1 -- 库存不足
end

-- 3. 原子性扣减库存
local newStock = redis.call('DECRBY', stockKey, quantity)
if newStock < 0 then
    redis.call('INCRBY', stockKey, quantity)
    return -1
end

-- 4. 批量设置（使用 MSET 减少网络往返，但这里需要不同过期时间，改用 pipeline 思路）
redis.call('SETEX', limitKey, limitTTL, "1")
redis.call('SETEX', mappingKey, limitTTL, orderNo)
redis.call('SETEX', "seckill:order:status:" .. orderNo, 300, orderJson)

-- 5. 更新用户订单列表（异步化，不影响主流程）
local userOrdersKey = "seckill:user:orders:zset:" .. userId
redis.call('ZADD', userOrdersKey, timestamp, orderNo)
redis.call('EXPIRE', userOrdersKey, 86400)

return 1