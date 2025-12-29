-- 高性能原子性回滚预扣库存、限购计数和订单映射
-- KEYS[1]: stockKey
-- KEYS[2]: limitKey  
-- KEYS[3]: mappingKey
-- ARGV[1]: quantity

local stockKey = KEYS[1]
local limitKey = KEYS[2]
local mappingKey = KEYS[3]
local quantity = tonumber(ARGV[1])

-- 参数校验
if not quantity or quantity <= 0 then
    return -1 -- 参数错误
end

-- 1. 回滚库存（使用 INCRBY 原子操作）
redis.call('INCRBY', stockKey, quantity)

-- 2. 批量清理限购和映射（减少网络往返）
local pipeline = {}
if redis.call('EXISTS', limitKey) == 1 then
    redis.call('DEL', limitKey)
end

if mappingKey and redis.call('EXISTS', mappingKey) == 1 then
    redis.call('DEL', mappingKey)
end

return 1
