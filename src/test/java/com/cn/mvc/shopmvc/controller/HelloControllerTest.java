package com.cn.mvc.shopmvc.controller;

import com.cn.mvc.shopmvc.service.PageVisitService;
import org.junit.Test;
import javax.servlet.http.*;
import java.lang.reflect.Field;
import static org.junit.Assert.*;

public class HelloControllerTest {
    @Test public void redisFailureDoesNotPreventRenderingTheDashboard() throws Exception {
        HelloController controller = new HelloController();
        Field field = HelloController.class.getDeclaredField("pageVisitService");
        field.setAccessible(true);
        field.set(controller, new PageVisitService() {
            @Override public void recordPageView(HttpServletRequest request, HttpServletResponse response) {
                throw new IllegalStateException("Redis unavailable");
            }
        });
        assertEquals("index", controller.sayHello(null,null));
    }
}
