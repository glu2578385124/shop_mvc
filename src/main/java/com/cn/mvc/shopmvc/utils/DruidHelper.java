package com.cn.mvc.shopmvc.utils;

import java.sql.*;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Druid JDBC Helper
 */
public class DruidHelper {

    private final String url = loadUrl();
    private Properties conf = new Properties();
    private Connection connection;

    public DruidHelper() {
        conf.setProperty("httpclient_impl", DruidHttpClient.class.getName());
        conf.setProperty("sqlTimeZone", "UTC");
    }

    private static String loadUrl() {
        String override = System.getProperty("druid.jdbc.url");
        if (override == null || override.trim().isEmpty()) override = System.getenv("DRUID_JDBC_URL");
        if (override != null && !override.trim().isEmpty()) return override.trim();
        String configured = System.getProperty("druid.config.file");
        if (configured == null || configured.trim().isEmpty()) configured = System.getenv("DRUID_CONFIG_FILE");
        boolean explicit = configured != null && !configured.trim().isEmpty();
        Path path = explicit ? Paths.get(configured) : Paths.get(System.getProperty("user.home"), ".shop_mvc", "druid.properties");
        Properties settings = new Properties();
        if (explicit || Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                settings.load(reader);
            } catch (IOException failure) {
                throw new IllegalStateException("Cannot read Druid configuration: " + path, failure);
            }
        }
        String value = settings.getProperty("url", "jdbc:avatica:remote:url=http://127.0.0.1:18888/druid/v2/sql/avatica/").trim();
        if (value.isEmpty()) throw new IllegalStateException("Druid JDBC url must not be empty");
        return value;
    }

    static {
        try {
            Class.forName("org.apache.calcite.avatica.remote.Driver");
        } catch (ClassNotFoundException e) {
            e.printStackTrace();
        }
    }

    /**
     * Connect to Druid Avatica through the configured endpoint (SSH tunnel by default).
     * @return
     */
    public Connection getConnection() {

        try {

            if (null == connection) {
                connection = DriverManager.getConnection(url, conf);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return connection;
    }

    /**
     * clean
     * @param connection
     * @param st
     * @param rs
     */
    public void close(Connection connection, Statement st, ResultSet rs) {
        try {
            if (rs!=null) {
                rs.close();
            }
            if (st!=null) {
                st.close();
            }
            if (connection!=null) {
                connection.close();
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

}
