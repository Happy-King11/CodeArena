#!lua name=codearena_seckill_v1
-- keys: stock, users, config, orders, stream. IDs stay strings (Snowflake).
local function check(keys, args)
    if #keys ~= 5 or (#args ~= 2 and #args ~= 3) or not string.match(args[1], '^%d+$')
            or not string.match(args[2], '^%d+$') then
        return false
    end
    local types = {'string','hash','hash','hash','stream'}
    for i, key in ipairs(keys) do
        local t = redis.call('TYPE', key).ok
        if t ~= types[i] and not (t == 'none' and (i == 2 or i == 4)) then
            return false
        end
    end
    return string.match(redis.call('GET', keys[1]), '^%d+$') ~= nil
end

redis.register_function('codearena_seckill_reserve_v1', function(keys, args)
    if not check(keys, args) then return 'UNAVAILABLE' end
    local uid, id = args[1], args[2]
    local previous = redis.call('HGET', keys[2], uid)
    if previous then return previous end
    local conf = redis.call('HMGET', keys[3], 'startAt', 'endAt', 'state')
    local now = redis.call('TIME')
    local ms = tonumber(now[1]) * 1000 + math.floor(tonumber(now[2]) / 1000)
    if conf[3] ~= 'ACTIVE' or not tonumber(conf[1]) or not tonumber(conf[2])
            or ms < tonumber(conf[1]) or ms >= tonumber(conf[2]) then return 'CLOSED' end
    if tonumber(redis.call('GET', keys[1])) < 1 then return 'SOLD_OUT' end
    if redis.call('HEXISTS', keys[4], id) == 1 then return 'CONFLICT' end
    redis.call('DECR', keys[1])
    redis.call('HSET', keys[2], uid, id)
    redis.call('HSET', keys[4], id, 'QUEUED:' .. uid)
    local result = redis.pcall('XADD', keys[5], '*', 'id', id, 'uid', uid, 'address', args[3] or '0')
    if type(result) == 'table' and result.err then
        redis.call('HDEL', keys[4], id)
        redis.call('HDEL', keys[2], uid)
        redis.call('INCR', keys[1])
        return 'UNAVAILABLE'
    end
    return id
end)

local function settle(keys, args, state)
    if not check(keys, args) then return 'UNAVAILABLE' end
    local uid, id = args[1], args[2]
    local status = redis.call('HGET', keys[4], id)
    if status == state .. ':' .. uid then return 'OK' end
    if status ~= 'QUEUED:' .. uid or redis.call('HGET', keys[2], uid) ~= id then
        return 'CONFLICT'
    end
    if state == 'FAILED' then
        redis.call('INCR', keys[1])
        redis.call('HDEL', keys[2], uid)
    end
    redis.call('HSET', keys[4], id, state .. ':' .. uid)
    return 'OK'
end

redis.register_function('codearena_seckill_confirm_v1', function(keys, args)
    return settle(keys, args, 'SUCCESS')
end)

redis.register_function('codearena_seckill_cancel_v1', function(keys, args)
    return settle(keys, args, 'FAILED')
end)
