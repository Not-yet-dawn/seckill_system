-- KEYS[1]: stockKey, KEYS[2]: frozenKey, KEYS[3]: limitKey, KEYS[4]: idempotentKey, KEYS[5]: operationKey
-- ARGV[1]: skuId, ARGV[2]: userId, ARGV[3]: activityId, ARGV[4]: bizRefId, ARGV[5]: quantity, ARGV[6]: currentTime

local stockKey = KEYS[1]
local frozenKey = KEYS[2]
local limitKey = KEYS[3]
local idempotentKey = KEYS[4]
local operationKey = KEYS[5]

local skuId = ARGV[1]
local userId = ARGV[2]
local activityId = ARGV[3]
local bizRefId = ARGV[4]
local quantity = tonumber(ARGV[5])
local currentTime = ARGV[6]

-- 1. 幂等检查 (如果已经回滚过)
if redis.call('GET', idempotentKey) then
    return {0, "已经回滚过"}
end

-- 2. 回滚逻辑库存
redis.call('INCRBY', stockKey, quantity)

-- 3. 扣减冻结库存
local frozenStock = tonumber(redis.call('GET', frozenKey) or "0")
if frozenStock >= quantity then
    redis.call('DECRBY', frozenKey, quantity)
end

-- 4. 回滚限购
if limitKey ~= "" then
    redis.call('DECRBY', limitKey, quantity)
end

-- 5. 记录回滚状态
redis.call('SETEX', idempotentKey, 86400, "1")
redis.call('HSET', operationKey, "skuId", skuId, "bizRefId", bizRefId, "quantity", quantity, "time", currentTime, "type", "rollback")

-- 6. 返回结果，包含状态、消息和当前冻结库存
return {1, "成功", redis.call('GET', frozenKey)}
