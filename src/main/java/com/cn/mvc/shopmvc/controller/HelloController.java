package com.cn.mvc.shopmvc.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * 大屏入口。
 *
 * 说明：UV/IP/PV 指标完全由实验指导书的任务24 原链路产出
 * （click.sh → click.log → Flume → Kafka click_log → FlinkActionTask → Redis），
 * 页面访问不再直接写入 shop:pv / shop:uv / shop:ip，避免污染原链路数据。
 */
@Controller
public class HelloController {

    @RequestMapping(path = "/hello")
    public String sayHello() {
        return "index";
    }
}
