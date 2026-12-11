package com.cn.mvc.shopmvc.controller;

import com.cn.mvc.shopmvc.service.PageVisitService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * @author: KING
 * @description:
 * @Date:Created in 2020-09-16 20:20
 */
@Controller
public class HelloController {
    private final Logger logger = LoggerFactory.getLogger(getClass());

    @Resource
    private PageVisitService pageVisitService;

    @RequestMapping(path = "/hello")
    public String sayHello(HttpServletRequest request, HttpServletResponse response){
        try {
            pageVisitService.recordPageView(request, response);
        } catch (RuntimeException failure) {
            logger.warn("Could not record dashboard page visit", failure);
        }
        return "index";
    }
}
