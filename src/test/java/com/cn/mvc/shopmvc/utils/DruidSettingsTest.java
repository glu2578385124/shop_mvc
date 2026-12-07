package com.cn.mvc.shopmvc.utils;

import org.junit.Test;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.Assert.*;

public class DruidSettingsTest {
    private String url() throws Exception {
        Field field = DruidHelper.class.getDeclaredField("url");
        field.setAccessible(true);
        return (String) field.get(new DruidHelper());
    }

    @Test
    public void explicitPrivateConfigurationSelectsTunnelEndpoint() throws Exception {
        Path file = Files.createTempFile("druid-settings", ".properties");
        String previous = System.getProperty("druid.config.file");
        try {
            Files.write(file, "url=jdbc:avatica:remote:url=http://127.0.0.1:28888/druid/v2/sql/avatica/\n".getBytes(StandardCharsets.UTF_8));
            System.setProperty("druid.config.file", file.toString());
            assertEquals("jdbc:avatica:remote:url=http://127.0.0.1:28888/druid/v2/sql/avatica/", url());
        } finally {
            restore("druid.config.file", previous);
            Files.deleteIfExists(file);
        }
    }

    @Test
    public void missingExplicitConfigurationFailsRatherThanUsingAnotherHost() throws Exception {
        Path folder = Files.createTempDirectory("druid-missing");
        String previous = System.getProperty("druid.config.file");
        try {
            System.setProperty("druid.config.file", folder.resolve("missing.properties").toString());
            try { url(); fail("Explicit unreadable configuration must fail"); }
            catch (IllegalStateException expected) { assertTrue(expected.getMessage().contains("Druid")); }
        } finally {
            restore("druid.config.file", previous);
            Files.deleteIfExists(folder);
        }
    }

    @Test
    public void jvmUrlOverrideTakesPrecedenceOverFile() throws Exception {
        String previous = System.getProperty("druid.jdbc.url");
        try {
            System.setProperty("druid.jdbc.url", "jdbc:avatica:remote:url=http://127.0.0.1:38888/druid/v2/sql/avatica/");
            assertEquals(System.getProperty("druid.jdbc.url"), url());
        } finally { restore("druid.jdbc.url", previous); }
    }

    private void restore(String key, String value) {
        if (value == null) System.clearProperty(key); else System.setProperty(key, value);
    }
}
