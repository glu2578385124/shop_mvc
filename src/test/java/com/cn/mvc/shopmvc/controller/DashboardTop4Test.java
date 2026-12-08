package com.cn.mvc.shopmvc.controller;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.cn.mvc.shopmvc.service.DashboardService;
import org.junit.Test;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.*;
import static org.junit.Assert.*;

public class DashboardTop4Test {
    @Test
    public void unmappedRegionRetainsItsPositionAndAmountInTopFour() throws Exception {
        LinkedHashMap<Integer, Double> ranking = new LinkedHashMap<>();
        ranking.put(16, 100d); ranking.put(999999, 90d);
        ranking.put(18, 80d); ranking.put(20, 70d);
        DashboardController controller = new DashboardController() {
            @Override protected boolean isDruidAvailable() { return true; }
        };
        DashboardService service = (DashboardService) Proxy.newProxyInstance(
                DashboardService.class.getClassLoader(), new Class<?>[]{DashboardService.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "dau": case "convert": return Collections.emptyList();
                        case "weekSale":
                            Map<String,Object> week = new HashMap<>();
                            week.put("twd", Collections.emptyList()); week.put("tw", Collections.emptyList());
                            week.put("lw", Collections.emptyList()); return week;
                        case "dayOrderNum": case "weekOrderNum": case "monthOrderNum": return 0L;
                        case "daySale": case "monthSale": return "0";
                        case "top4AreaSale": return ranking;
                        default: return Collections.emptyMap();
                    }
                });
        Field field = DashboardController.class.getDeclaredField("service");
        field.setAccessible(true); field.set(controller, service);
        StringWriter output = new StringWriter(); controller.list(new PrintWriter(output));
        JSONObject top = JSON.parseObject(output.toString()).getJSONObject("top4sale");
        assertEquals("Do not silently drop the second-place region", 4, top.getJSONArray("area").size());
        assertEquals(Arrays.asList(100d, 90d, 80d, 70d), JSON.parseArray(top.getJSONArray("value").toJSONString(), Double.class));
        assertEquals("\u672a\u77e5\u5730\u533a\uff08999999\uff09", top.getJSONArray("area").getString(1));
        assertEquals("\u6c5f\u82cf\u7701", top.getJSONArray("area").getString(0));
    }
}
