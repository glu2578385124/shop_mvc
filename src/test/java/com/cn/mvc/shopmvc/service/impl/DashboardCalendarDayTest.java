package com.cn.mvc.shopmvc.service.impl;

import org.junit.Test;
import java.lang.reflect.Proxy;
import java.sql.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.logging.Logger;
import static org.junit.Assert.*;

public class DashboardCalendarDayTest {
    @Test
    public void allTodayPanelsUseTheShanghaiCalendarDateAndExcludeTomorrow() throws Exception {
        List<String> queries = new ArrayList<>();
        List<Properties> connectionProperties = new ArrayList<>();
        Driver driver = new Driver() {
            public boolean acceptsURL(String url) { return "jdbc:dashboard-calendar:test".equals(url); }
            public java.sql.Connection connect(String url, Properties info) {
                if (!acceptsURL(url)) return null;
                connectionProperties.add(info);
                ResultSet result = (ResultSet) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{ResultSet.class},
                        (p, m, a) -> m.getName().equals("next") ? false : null);
                Statement statement = (Statement) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{Statement.class},
                        (p, m, a) -> {
                            if (m.getName().equals("executeQuery")) { queries.add((String) a[0]); return result; }
                            return null;
                        });
                return (java.sql.Connection) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{java.sql.Connection.class},
                        (p, m, a) -> m.getName().equals("createStatement") ? statement : null);
            }
            public DriverPropertyInfo[] getPropertyInfo(String url, Properties info) { return new DriverPropertyInfo[0]; }
            public int getMajorVersion() { return 1; }
            public int getMinorVersion() { return 0; }
            public boolean jdbcCompliant() { return false; }
            public Logger getParentLogger() { return Logger.getGlobal(); }
        };
        String previous = System.getProperty("druid.jdbc.url");
        DriverManager.registerDriver(driver);
        System.setProperty("druid.jdbc.url", "jdbc:dashboard-calendar:test");
        try {
            DashboardServiceImpl service = new DashboardServiceImpl();
            service.hourSale(); service.daySale(); service.dayOrderNum();
            service.areaOrderNum(); service.areaOrderState(); service.top4AreaSale();
            assertEquals("All six today queries must be exercised", 6, queries.size());
            LocalDate today = LocalDate.now(ZoneId.of("Asia/Shanghai"));
            for (String query : queries) {
                assertTrue("Must start at local midnight: " + query,
                        query.contains("\"__time\" >= TIMESTAMP '" + today + " 00:00:00'"));
                assertTrue("Must exclude tomorrow: " + query,
                        query.contains("\"__time\" < TIMESTAMP '" + today.plusDays(1) + " 00:00:00'"));
            }
            for (Properties properties : connectionProperties)
                assertEquals("Match the existing naive timestamp ingestion convention", "UTC", properties.getProperty("sqlTimeZone"));
        } finally {
            DriverManager.deregisterDriver(driver);
            if (previous == null) System.clearProperty("druid.jdbc.url");
            else System.setProperty("druid.jdbc.url", previous);
        }
    }
}
