-- KEYS[1]: dedupKey
-- KEYS[2]: stock:logic:{skuId}
-- KEYS[3]: order:req:{skuId}
-- ARGV[1]: dedupKeyTTL (seconds)
-- ARGV[2]: orderJson

-- 检查幂等 Key 是否存在
if redis.call('EXISTS', KEYS[1]) == 1 then
    return 0 -- 重复请求
end

-- 检查逻辑库存是否充足
local currentStock = tonumber(redis.call('GET', KEYS[2]))
if not currentStock or currentStock <= 0 then
    return -1 -- 库存不足
end

-- 原子性地扣减逻辑库存
local newStock = redis.call('DECR', KEYS[2])
if newStock < 0 then
    redis.call('INCR', KEYS[2]) -- 扣减失败，回滚
    return -1 -- 库存不足
end

-- 将秒杀请求 JSON 入队
redis.call('LPUSH', KEYS[3], ARGV[2])

-- 设置幂等 Key 的过期时间
redis.call('SETEX', KEYS[1], tonumber(ARGV[1]), 1)

return 1 -- 成功