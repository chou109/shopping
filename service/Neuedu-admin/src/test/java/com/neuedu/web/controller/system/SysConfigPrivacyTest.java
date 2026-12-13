package com.neuedu.web.controller.system;

import com.neuedu.common.annotation.Log;
import com.neuedu.system.domain.SysConfig;
import com.neuedu.system.service.ISysConfigService;
import org.junit.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.List;

import static org.junit.Assert.*;

public class SysConfigPrivacyTest {
    @Test
    public void listOmitsSensitiveValuesAndNotesWithoutLosingOrdinarySettings() throws Exception {
        SysConfigController controller = new SysConfigController() {
            @Override
            protected void startPage() { }
        };
        SysConfig initial = setting("sys.user.initPassword");
        SysConfig key = setting("test.api_key");
        SysConfig theme = setting("sys.index.theme");
        Field field = SysConfigController.class.getDeclaredField("configService");
        field.setAccessible(true);
        field.set(controller, Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{ISysConfigService.class}, (proxy, method, args) -> List.of(initial, key, theme)));

        assertEquals(3, controller.list(new SysConfig()).getRows().size());
        for (SysConfig hidden : List.of(initial, key)) {
            assertNull(hidden.getConfigValue());
            assertNull(hidden.getRemark());
        }
        assertEquals("sample", theme.getConfigValue());
        assertEquals("note", theme.getRemark());
    }

    @Test
    public void changingSettingsDoesNotRecordRequestBodiesAndKeysRequireQueryPermission() throws Exception {
        for (String method : List.of("add", "edit")) {
            Log log = SysConfigController.class.getMethod(method, SysConfig.class).getAnnotation(Log.class);
            assertNotNull(log);
            assertFalse(log.isSaveRequestData());
        }
        PreAuthorize byKey = SysConfigController.class.getMethod("getConfigKey", String.class).getAnnotation(PreAuthorize.class);
        assertEquals("@ss.hasPermi('system:config:query')", byKey.value());
    }

    private SysConfig setting(String key) {
        SysConfig config = new SysConfig();
        config.setConfigKey(key);
        config.setConfigValue("sample");
        config.setRemark("note");
        return config;
    }
}
