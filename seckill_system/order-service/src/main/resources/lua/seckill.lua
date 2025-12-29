-- 秒杀Lua脚本：原子性预扣库存和排队
-- 参数：
-- KEYS[1]: 逻辑库存键 (stock:logic:{skuId})
-- KEYS[2]: 排队队列键 (order:req:{skuId})
-- KEYS[3]: 幂等键 (order:dedup:{orderNo})
-- ARGV[1]: 订单号
-- ARGV[2]: 用户ID
-- ARGV[3]: SKU ID
-- ARGV[4]: 数量
-- ARGV[5]: 活动ID

local stockKey = KEYS[1]
local queueKey = KEYS[2]
local dedupKey = KEYS[3]
local orderNo = ARGV[1]
local userId = ARGV[2]
local skuId = ARGV[3]
local quantity = tonumber(ARGV[4])
local activityId = ARGV[5]

-- 1. 幂等检查
if redis.call('EXISTS', dedupKey) == 1 then
    return {0, "订单已提交，请勿重复操作"}
end

-- 2. 逻辑库存检查
local currentStock = tonumber(redis.call('GET', stockKey))
if currentStock == nil or currentStock < quantity then
    return {0, "库存不足"}
end

-- 3. 原子扣减逻辑库存
local newStock = redis.call('DECRBY', stockKey, quantity)
if newStock < 0 then
    -- 回滚扣减
    redis.call('INCRBY', stockKey, quantity)
    return {0, "库存不足"}
end

-- 4. 生成订单JSON
local orderJson = string.format('{"orderNo":"%s","userId":"%s","skuId":"%s","quantity":%d,"activityId":"%s"}', 
                               orderNo, userId, skuId, quantity, activityId)

-- 5. 将订单JSON推入排队队列
redis.call('RPUSH', queueKey, orderJson)

-- 6. 设置幂等键，防止重复提交 (TTL设置为24小时)
redis.call('SET', dedupKey, '1', 'EX', 86400)

-- 7. 返回成功
return {1, "成功", orderJson}