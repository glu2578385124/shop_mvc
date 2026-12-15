package com.cn.mvc.shopmvc.controller;

import org.junit.Test;
import static org.junit.Assert.*;

public class HelloControllerTest {
    @Test public void rendersDashboard() {
        assertEquals("index", new HelloController().sayHello());
    }
}
