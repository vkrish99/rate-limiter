-- Sliding window rate limiter
-- KEYS[1] = rate limit key
-- ARGV[1] = current timestamp (ms)
-- ARGV[2] = window size (ms)
-- ARGV[3] = max requests per window
-- ARGV[4] = unique request id
--
-- Returns: {allowed (0/1), remaining, retry_after_ms}

local key        = KEYS[1]
local now        = tonumber(ARGV[1])
local window     = tonumber(ARGV[2])
local limit      = tonumber(ARGV[3])
local request_id = ARGV[4]

-- 1. Remove all entries outside the current window
redis.call('ZREMRANGEBYSCORE', key, 0, now - window)

-- 2. Count how many requests are in the window
local count = tonumber(redis.call('ZCARD', key))

if count < limit then
    -- 3a. Under limit — record this request and allow
    redis.call('ZADD', key, now, request_id)
    -- TTL slightly larger than window so Redis can GC the key
    redis.call('PEXPIRE', key, window + 1000)
    return {1, limit - count - 1, 0}
else
    -- 3b. Over limit — find when the oldest entry will expire
    local oldest = redis.call('ZRANGE', key, 0, 0, 'WITHSCORES')
    local retry_after = 0
    if oldest and #oldest >= 2 then
        retry_after = math.max(0, tonumber(oldest[2]) + window - now)
    end
    return {0, 0, retry_after}
end
