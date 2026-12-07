package com.cn.mvc.shopmvc.controller;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.cn.mvc.shopmvc.service.DashboardService;
import org.junit.Test;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.Collections;
import static org.junit.Assert.*;

public class DashboardAvailabilityTest {
    @Test
    public void unavailableDruidPreservesRedisMetricsWithoutReportingZeroOrders() throws Exception {
        DashboardController controller = new DashboardController() {
            @Override
            protected boolean isDruidAvailable() { return false; }
        };
        DashboardService service = (DashboardService) Proxy.newProxyInstance(
                DashboardService.class.getClassLoader(), new Class<?>[]{DashboardService.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("dau")) return Collections.singletonList(Collections.singletonMap("value", "63"));
                    if (method.getName().equals("convert")) return Collections.singletonList(Collections.singletonMap("value", "10000"));
                    throw new AssertionError("Unavailable Druid must not trigger " + method.getName());
                });
        Field field = DashboardController.class.getDeclaredField("service");
        field.setAccessible(true);
        field.set(controller, service);
        StringWriter output = new StringWriter();
        controller.list(new PrintWriter(output));
        JSONObject response = JSON.parseObject(output.toString());
        assertEquals(Boolean.FALSE, response.getBoolean("druidAvailable"));
        assertEquals("63", response.getJSONArray("visitor").getJSONObject(0).getString("value"));
        assertEquals("10000", response.getJSONArray("convert").getJSONObject(0).getString("value"));
        assertNull("Connection failure must not become an order count of zero", response.get("orderNum"));
    }
}
