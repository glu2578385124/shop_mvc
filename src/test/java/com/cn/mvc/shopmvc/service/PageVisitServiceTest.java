package com.cn.mvc.shopmvc.service;

import com.cn.mvc.shopmvc.utils.RedisUtil;
import org.junit.*;
import redis.clients.jedis.*;
import javax.servlet.http.*;
import java.lang.reflect.Proxy;
import java.time.*;
import java.util.*;
import static org.junit.Assert.*;

public class PageVisitServiceTest {
    private JedisPool previous;
    private final List<List<String>> calls = new ArrayList<>();
    private final Map<String,String> headers = new HashMap<>();
    private final String id = "c077bb62-44b6-4307-b1d6-86bd949e9e50";

    @Before public void captureRedisBoundary() {
        previous = RedisUtil.jedisPool;
        RedisUtil.jedisPool = new JedisPool() {
            @Override public Jedis getResource() { return new Jedis() {
                @Override public Object eval(String script, List<String> keys, List<String> args) {
                    List<String> call = new ArrayList<>(keys); call.addAll(args); calls.add(call);
                    return Arrays.asList(1L,1L,1L);
                }
                @Override public void close() {}
            }; }
        };
    }
    @After public void restoreRedis() { RedisUtil.jedisPool.close(); RedisUtil.jedisPool = previous; }
    private PageVisitService service(String instant) {
        return new PageVisitService(RedisUtil.build(), Clock.fixed(Instant.parse(instant), ZoneOffset.UTC));
    }
    private HttpServletRequest request(String method, Cookie[] cookies, String peer, boolean secure) {
        return (HttpServletRequest) Proxy.newProxyInstance(getClass().getClassLoader(),new Class<?>[]{HttpServletRequest.class},(p,m,a)->{
            switch(m.getName()) {
                case "getMethod": return method;
                case "getCookies": return cookies;
                case "getRemoteAddr": return peer;
                case "getContextPath": return "/shop";
                case "isSecure": return secure;
                case "getHeader": return "203.0.113.99";
                default: return null;
            }
        });
    }
    private HttpServletResponse response() {
        return (HttpServletResponse) Proxy.newProxyInstance(getClass().getClassLoader(),new Class<?>[]{HttpServletResponse.class},(p,m,a)->{
            if(m.getName().equals("addHeader")||m.getName().equals("setHeader")) headers.put((String)a[0],(String)a[1]);
            return null;
        });
    }
    @Test public void firstVisitCreatesPersistentCookieAndUsesShanghaiDateAndPeerIp() {
        service("2026-12-10T18:00:00Z").recordPageView(request("GET",null,"198.51.100.20",true),response());
        assertEquals(1,calls.size());
        assertEquals(Arrays.asList("shop:pv","shop:uv","shop:ip","shop:guid:20261211","shop:ip:20261211"),calls.get(0).subList(0,5));
        assertEquals("20261211",calls.get(0).get(5));
        assertTrue(calls.get(0).get(6).startsWith("web:"));
        assertEquals("198.51.100.20",calls.get(0).get(7));
        String cookie=headers.get("Set-Cookie");
        assertNotNull(cookie); assertTrue(cookie.contains("HttpOnly")); assertTrue(cookie.contains("SameSite=Lax"));
        assertTrue(cookie.contains("Secure")); assertTrue(cookie.contains("Path=/shop/")); assertTrue(cookie.contains("Max-Age=31536000"));
        assertEquals(calls.get(0).get(6).substring(4),cookie.substring(cookie.indexOf('=')+1,cookie.indexOf(';')));
    }
    @Test public void refreshingReusesBrowserIdentityAndNormalizesLocalhostIp() {
        PageVisitService service=service("2026-12-11T00:00:00Z");
        Cookie[] cookies={new Cookie("shop_visitor",id)};
        service.recordPageView(request("GET",cookies,"::1",false),response());
        service.recordPageView(request("GET",cookies,"127.0.0.1",false),response());
        assertEquals(2,calls.size());
        assertEquals("web:"+id,calls.get(0).get(6)); assertEquals(calls.get(0),calls.get(1));
        assertNull(headers.get("Set-Cookie"));
    }
    @Test public void newDayUsesNewDeduplicationSetsWithoutChangingBrowserIdentity() {
        Cookie[] cookies={new Cookie("shop_visitor",id)};
        service("2026-12-11T15:59:59Z").recordPageView(request("GET",cookies,"198.51.100.20",false),response());
        service("2026-12-11T16:00:00Z").recordPageView(request("GET",cookies,"198.51.100.20",false),response());
        assertEquals("20261211",calls.get(0).get(5)); assertEquals("20261212",calls.get(1).get(5));
        assertEquals(calls.get(0).get(6),calls.get(1).get(6));
    }
    @Test public void headAndPollingRequestsAreNotPageViews() {
        PageVisitService service=service("2026-12-11T00:00:00Z");
        service.recordPageView(request("HEAD",null,"127.0.0.1",false),response());
        service.recordPageView(request("POST",null,"127.0.0.1",false),response());
        assertTrue(calls.isEmpty()); assertTrue(headers.isEmpty());
    }
    @Test public void invalidCookieIsReplacedInsteadOfBecomingACounterIdentity() {
        service("2026-12-11T00:00:00Z").recordPageView(request("GET",new Cookie[]{new Cookie("shop_visitor","bad-value")},"127.0.0.1",false),response());
        assertNotNull(headers.get("Set-Cookie")); assertFalse(calls.get(0).get(6).contains("bad-value"));
        assertFalse(headers.get("Set-Cookie").contains("; Secure"));
    }
}
