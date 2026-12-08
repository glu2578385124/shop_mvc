package com.cn.mvc.shopmvc.utils;
import com.alibaba.fastjson.*;
import com.cn.mvc.shopmvc.beans.AreaBean;
import org.junit.Test;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import static org.junit.Assert.*;

public class AreaUtilMappingTest {
    @Test public void everyKnownBusinessIdMatchesTheDatabaseDictionary() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (InputStream input = getClass().getResourceAsStream("/areas-dictionary-sample.json")) {
            assertNotNull(input); byte[] buffer = new byte[4096]; int read;
            while ((read = input.read(buffer)) != -1) bytes.write(buffer, 0, read);
        }
        JSONArray rows = JSON.parseArray(new String(bytes.toByteArray(), StandardCharsets.UTF_8));
        Map<Long, AreaBean> actual = AreaUtil.getAreaMaps();
        for (int i = 0; i < rows.size(); i++) {
            JSONObject row = rows.getJSONObject(i); long id = row.getLongValue("areaId");
            assertNotNull("Missing business areaId=" + id, actual.get(id));
            assertEquals("Wrong name for business areaId=" + id, row.getString("areaName"), actual.get(id).getName());
        }
        assertNull("ID 1 has no record in the source dictionary", actual.get(1L));
        assertEquals("Anqing is a city under Anhui", actual.get(3L).getCode(), actual.get(36L).getParentCode());
    }
}
