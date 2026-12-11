package com.cn.mvc.shopmvc.utils;

import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.JedisPoolConfig;

import java.io.Serializable;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collection;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.function.Function;

/**
 * Redis工具类
 */
public class RedisUtil implements Serializable {

    private static final long serialVersionUID = -8924898642817729421L;

    public static volatile JedisPool jedisPool;
    private static String host = "hadoop-13";
    private static int port = 6379;
    private static int timeout = 10 * 1000;


    private RedisUtil() {
    }

    public static RedisUtil build() {
        Properties settings = loadSettings();
        return build(setting(settings, "host", "REDIS_HOST", host),
                Integer.parseInt(setting(settings, "port", "REDIS_PORT", String.valueOf(port))),
                Integer.parseInt(setting(settings, "timeout", "REDIS_TIMEOUT", String.valueOf(timeout))),
                setting(settings, "password", "REDIS_PASSWORD", null));
    }

    public static RedisUtil build(String host, int port) {
        return build(host, port, timeout);
    }

    public static RedisUtil build(String host, int port, int timeout) {
        return build(host, port, timeout, setting(loadSettings(), "password", "REDIS_PASSWORD", null));
    }

    private static Properties loadSettings() {
        String configured = System.getProperty("redis.config.file");
        if (configured == null || configured.trim().isEmpty()) configured = System.getenv("REDIS_CONFIG_FILE");
        boolean explicit = configured != null && !configured.trim().isEmpty();
        Path path = explicit ? Paths.get(configured) : Paths.get(System.getProperty("user.home"), ".shop_mvc", "redis.properties");
        Properties settings = new Properties();
        if (explicit || Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                settings.load(reader);
            } catch (IOException error) {
                throw new IllegalStateException("无法读取 Redis 外部配置文件：" + path, error);
            }
        }
        return settings;
    }

    private static String setting(Properties settings, String key, String environment, String fallback) {
        String value = System.getenv(environment);
        return value != null && !value.isEmpty() ? value : settings.getProperty(key, fallback);
    }

    private static RedisUtil build(String host, int port, int timeout, String password) {
        JedisPoolConfig config = new JedisPoolConfig();
        config.setMaxTotal(1024);
        config.setMaxIdle(10);
        config.setMinIdle(10);
        config.setMaxWaitMillis(1000);
        config.setMaxWaitMillis(1000);
        config.setTestOnBorrow(true);
        config.setTestOnReturn(true);
        if (jedisPool == null) {
            synchronized (RedisUtil.class) {
                if (jedisPool == null) {
                    jedisPool = new JedisPool(config, host, port, timeout, password);
                }
            }
        }
        return new RedisUtil();
    }

    /** Borrow a connection; direct callers must close it to return it to the pool. */
    public Jedis getClient() {
        return jedisPool.getResource();
    }

    private <T> T execute(Function<Jedis, T> command) {
        try (Jedis connection = getClient()) {
            return command.apply(connection);
        }
    }

    /** Count one page request and deduplicate today's browser/IP in one Redis operation. */
    public void recordPageView(String date, String visitorId, String ip) {
        String script = "local pv = redis.call('HINCRBY', KEYS[1], ARGV[1], 1) "
                + "if redis.call('SADD', KEYS[4], ARGV[2]) == 1 then "
                + "redis.call('HINCRBY', KEYS[2], ARGV[1], 1) end "
                + "if redis.call('SADD', KEYS[5], ARGV[3]) == 1 then "
                + "redis.call('HINCRBY', KEYS[3], ARGV[1], 1) end return pv";
        execute(jedis -> jedis.eval(script,
                Arrays.asList("shop:pv", "shop:uv", "shop:ip", "shop:guid:" + date, "shop:ip:" + date),
                Arrays.asList(date, visitorId, ip)));
    }

    public void close() {
        if (!jedisPool.isClosed()) {
            jedisPool.close();
        }
    }

    /**
     * 删除key
     *
     * @param key
     */
    public void delete(String key) {
        execute(jedis -> jedis.del(key));
    }

    /**
     * 批量删除key
     *
     * @param keys
     */
    public void delete(Collection<String> keys) {
        execute(jedis -> jedis.del((String[]) keys.toArray()));
    }

    /**
     * 序列化key
     *
     * @param key
     * @return
     */
    public byte[] dump(String key) {
        return execute(jedis -> jedis.dump(key));
    }

    /**
     * 是否存在key
     *
     * @param key
     * @return
     */
    public boolean hasKey(String key) {
        return execute(jedis -> jedis.exists(key));
    }

    /**
     * 设置过期时间
     *
     * @param key
     * @param timeout: seconds
     * @return
     */
    public Long expire(String key, int timeout) {
        return execute(jedis -> jedis.expire(key, timeout));
    }

    /**
     * 设置过期时间
     *
     * @param key
     * @param milliseconds
     * @return
     */
    public Long expireAt(String key, long milliseconds) {
        return execute(jedis -> jedis.expireAt(key, milliseconds));
    }

    /**
     * 查找匹配的key
     *
     * @param pattern
     * @return
     */
    public Set<String> keys(String pattern) {
        return execute(jedis -> jedis.keys(pattern));
    }

    /**
     * 将当前数据库的 key 移动到给定的数据库 db 当中
     *
     * @param key
     * @param dbIndex
     * @return
     */
    public Long move(String key, int dbIndex) {
        return execute(jedis -> jedis.move(key, dbIndex));
    }

    /**
     * 移除 key 的过期时间，key 将持久保持
     *
     * @param key
     * @return
     */
    public Long persist(String key) {
        return execute(jedis -> jedis.persist(key));
    }

    /**
     * 从当前数据库中随机返回一个 key
     *
     * @return
     */
    public String randomKey() {
        return execute(jedis -> jedis.randomKey());
    }

    /**
     * 修改 key 的名称
     *
     * @param oldKey
     * @param newKey
     */
    public void rename(String oldKey, String newKey) {
        execute(jedis -> jedis.rename(oldKey, newKey));
    }

    /**
     * 返回 key 所储存的值的类型
     *
     * @param key
     * @return
     */
    public String type(String key) {
        return execute(jedis -> jedis.type(key));
    }

    /** -------------------string相关操作--------------------- */

    /**
     * 设置指定 key 的值
     * @param key
     * @param value
     */
    public void set(String key, String value) {
        execute(jedis -> jedis.set(key, value));
    }

    /**
     * 获取指定 key 的值
     * @param key
     * @return
     */
    public String get(String key) {
        return execute(jedis -> jedis.get(key));
    }

    /**
     * 返回 key 中字符串值的子字符
     * @param key
     * @param start
     * @param end
     * @return
     */
    public String getRange(String key, long start, long end) {
        return execute(jedis -> jedis.getrange(key, start, end));
    }

    /**
     * 获取正则匹配的key集合
     * @param keyPattern
     * @return
     */
    public Set<String> getKeys(String keyPattern) {
        return execute(jedis -> jedis.keys(keyPattern));
    }

    /**
     * 获取匹配key的value集合
     * @param keys
     * @return
     */
    public List<String> getValues(Collection<String> keys) {
        return execute(jedis -> jedis.mget(keys.toArray(new String[] {})));
    }

    /**
     * 将给定 key 的值设为 value ，并返回 key 的旧值(old value)
     * @param key
     * @param value
     * @return
     */
    public String getAndSet(String key, String value) {
        return execute(jedis -> jedis.getSet(key, value));
    }

    /**
     * 对 key 所储存的字符串值，获取指定偏移量上的位(bit)
     * @param key
     * @param offset
     * @return
     */
    public Boolean getBit(String key, long offset) {
        return execute(jedis -> jedis.getbit(key, offset));
    }

    /**
     * 批量获取
     * @param keys
     * @return
     */
    public List<String> multiGet(Collection<String> keys) {
        return execute(jedis -> jedis.mget((String[]) keys.toArray()));
    }

    /**
     * 设置ASCII码, 字符串'a'的ASCII码是97, 转为二进制是'01100001',
     * 此方法是将二进制第offset位值变为value
     * @param key
     * @param offset 位置
     * @param value  值,true为1, false为0
     * @return
     */
    public boolean setBit(String key, long offset, boolean value) {
        return execute(jedis -> jedis.setbit(key, offset, value));
    }

    /**
     * 将值 value 关联到 key ，并将 key 的过期时间设为 timeout
     * @param key
     * @param value
     * @param timeout 过期时间
     */
    public void setEx(String key, String value, long timeout) {
        execute(jedis -> jedis.psetex(key, timeout, value));
    }

    /**
     * 用 value 参数覆写给定 key 所储存的字符串值，从偏移量 offset 开始
     * @param key
     * @param value
     * @param offset 从指定位置开始覆写
     */
    public void setRange(String key, String value, long offset) {
        execute(jedis -> jedis.setrange(key, offset, value));
    }

    /**
     * 获取字符串的长度
     * @param key
     * @return
     */
    public Long size(String key) {
        return execute(jedis -> jedis.hlen(key));
    }

    /**
     * 批量添加
     * @param maps
     */
    public void multiSet(Map<String, String> maps) {
        maps.forEach((k, v) -> {
            execute(jedis -> jedis.set(k, v));
        });
    }

    /**
     * 增加(自增长), 负数则为自减
     * @param key
     * @param increment
     * @return
     */
    public Long incrBy(String key, long increment) {
        return execute(jedis -> jedis.incrBy(key, increment));
    }
    /**
     * 自增（浮点）
     *
     * @param key
     * @param increment
     * @return
     */
    public Double incrByFloat(String key, double increment) {
        return execute(jedis -> jedis.incrByFloat(key, increment));
    }

    /**
     * 追加到末尾
     *
     * @param key
     * @param value
     * @return
     */
    public Long append(String key, String value) {
        return execute(jedis -> jedis.append(key, value));
    }

    /** -------------------hash相关操作------------------------- */

    /**
     * 获取存储在哈希表中指定字段的值
     *
     * @param key
     * @param field
     * @return
     */
    public Object hGet(String key, String field) {
        return execute(jedis -> jedis.hget(key, field));
    }

    /**
     * 获取Set集合数量
     *
     * @param key
     * @return
     */
    public Long sCard(String key) {
        return execute(jedis -> jedis.scard(key));
    }

    /**
     * 获取所有给定字段的值
     *
     * @param key
     * @return
     */
    public Map<String, String> hGetAll(String key) {
        return execute(jedis -> jedis.hgetAll(key));
    }

    /**
     * 获取所有给定字段的值
     *
     * @param key
     * @param fields
     * @return
     */
    public List<String> hMultiGet(String key, Collection<Object> fields) {
        return execute(jedis -> jedis.hmget(key, (String[]) fields.toArray()));
    }

    public void hPut(String key, String hashKey, String value) {
        execute(jedis -> jedis.hset(key, hashKey, value));
    }

    public void hPutAll(String key, Map<String, String> maps) {
        execute(jedis -> jedis.hmset(key, maps));
    }

    public static void main(String[] args) {
        Jedis client = RedisUtil.build().getClient();
//  System.out.println(client.get("q_visitor"));
//  System.out.println(client.mget("q_visitor"));
        System.out.println(client.keys("*"));

        Set<String> keys = client.keys("dim_og_*");
        String[] a = new String[]{};
        String[] array = keys.toArray(a);
        System.out.println(client.mget(array));
        System.out.println(keys);
//  System.out.println(client.hgetAll("q_visitor"));

        client.close();
        jedisPool.close();

    }
}
