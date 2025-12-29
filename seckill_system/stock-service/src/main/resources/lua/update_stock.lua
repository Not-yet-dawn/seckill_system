-- KEYS[1]: stockKey, KEYS[2]: frozenKey, KEYS[3]: idempotentKey, KEYS[4]: operationKey
-- ARGV[1]: skuId, ARGV[2]: bizRefId, ARGV[3]: quantity, ARGV[4]: currentTime

local stockKey = KEYS[1]
local frozenKey = KEYS[2]
local idempotentKey = KEYS[3]
local operationKey = KEYS[4]

local skuId = ARGV[1]
local bizRefId = ARGV[2]
local quantity = tonumber(ARGV[3])
local currentTime = ARGV[4]

-- 1. 幂等检查
if redis.call('GET', idempotentKey) then
    return {0, "重复操作"}
end

-- 2. 检查并扣减冻结库存
local frozenStock = tonumber(redis.call('GET', frozenKey) or "0")
if frozenStock < quantity then
    return {-1, "冻结库存不足"}
end

redis.call('DECRBY', frozenKey, quantity)

-- 3. 记录操作日志
redis.call('SETEX', idempotentKey, 86400, "1")
redis.call('HSET', operationKey, "skuId", skuId, "bizRefId", bizRefId, "quantity", quantity, "time", currentTime, "type", "update")

-- 4. 返回结果
return {1, "成功", redis.call('GET', frozenKey)}
