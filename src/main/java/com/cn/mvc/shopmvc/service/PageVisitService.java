package com.cn.mvc.shopmvc.service;

import com.cn.mvc.shopmvc.utils.RedisUtil;
import org.springframework.stereotype.Service;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class PageVisitService {
    private static final String COOKIE_NAME = "shop_visitor";
    private static final Pattern UUID_VALUE = Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
    private final RedisUtil redis;
    private final Clock clock;

    public PageVisitService() { this(RedisUtil.build(), Clock.systemUTC()); }

    PageVisitService(RedisUtil redis, Clock clock) {
        this.redis = redis;
        this.clock = clock;
    }

    public void recordPageView(HttpServletRequest request, HttpServletResponse response) {
        if (!"GET".equals(request.getMethod())) return;
        response.setHeader("Cache-Control", "no-store");
        String visitor = null;
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (cookie != null && COOKIE_NAME.equals(cookie.getName()) && cookie.getValue() != null
                        && UUID_VALUE.matcher(cookie.getValue()).matches()) {
                    visitor = UUID.fromString(cookie.getValue()).toString();
                    break;
                }
            }
        }
        if (visitor == null) {
            visitor = UUID.randomUUID().toString();
            String context = request.getContextPath();
            String path = context == null || context.isEmpty() ? "/" : context + "/";
            response.addHeader("Set-Cookie", COOKIE_NAME + "=" + visitor
                    + "; Max-Age=31536000; Path=" + path + "; HttpOnly; SameSite=Lax"
                    + (request.isSecure() ? "; Secure" : ""));
        }
        // Use the actual connection peer. Untrusted X-Forwarded-For headers cannot create IPs.
        String ip = request.getRemoteAddr();
        if (ip == null || ip.trim().isEmpty()) throw new IllegalStateException("Missing page request peer address");
        if ("::1".equals(ip) || "0:0:0:0:0:0:0:1".equals(ip) || "::ffff:127.0.0.1".equalsIgnoreCase(ip)) ip = "127.0.0.1";
        String day = LocalDate.now(clock.withZone(ZoneId.of("Asia/Shanghai"))).format(DateTimeFormatter.BASIC_ISO_DATE);
        redis.recordPageView(day, "web:" + visitor, ip);
    }
}
