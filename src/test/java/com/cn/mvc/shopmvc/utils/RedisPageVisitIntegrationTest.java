package com.cn.mvc.shopmvc.utils;

import org.junit.*;
import redis.clients.jedis.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.Assert.*;

/** Opt in with -Dredis.visit.integration=true; only random test fields/sets are removed. */
public class RedisPageVisitIntegrationTest {
    @Test public void atomicPageCountsDeduplicateConcurrentRequestsAndSeparateDays() throws Exception {
        Assume.assumeTrue(Boolean.getBoolean("redis.visit.integration"));
        String first = "test-web-" + UUID.randomUUID();
        String second = first + "-next";
        JedisPool previous = RedisUtil.jedisPool;
        RedisUtil.jedisPool = null;
        RedisUtil redis = RedisUtil.build();
        ExecutorService workers = Executors.newFixedThreadPool(8);
        try {
            List<Future<?>> requests = new ArrayList<>();
            for (int i=0;i<40;i++) requests.add(workers.submit(() -> redis.recordPageView(first,"web:same-browser","192.0.2.120")));
            for (Future<?> request : requests) request.get(20,TimeUnit.SECONDS);
            assertCounts(redis,first,"40","1","1");
            redis.recordPageView(first,"web:second-browser","192.0.2.120");
            assertCounts(redis,first,"41","2","1");
            redis.recordPageView(first,"web:same-browser","192.0.2.121");
            assertCounts(redis,first,"42","2","2");
            redis.recordPageView(second,"web:same-browser","192.0.2.120");
            assertCounts(redis,second,"1","1","1");
        } finally {
            workers.shutdownNow(); workers.awaitTermination(10,TimeUnit.SECONDS);
            try (Jedis jedis=redis.getClient()) {
                for (String day : Arrays.asList(first,second)) {
                    for(String key:Arrays.asList("shop:pv","shop:uv","shop:ip")) jedis.hdel(key,day);
                    jedis.del("shop:guid:"+day,"shop:ip:"+day);
                }
            } finally {redis.close(); RedisUtil.jedisPool=previous;}
        }
    }
    private void assertCounts(RedisUtil redis,String day,String pv,String uv,String ip) {
        try (Jedis jedis=redis.getClient()) {
            assertEquals(pv,jedis.hget("shop:pv",day));
            assertEquals(uv,jedis.hget("shop:uv",day));
            assertEquals(ip,jedis.hget("shop:ip",day));
        }
    }
}
