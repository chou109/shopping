package com.neuedu.web.controller.monitor;

import com.neuedu.common.constant.CacheConstants;
import com.neuedu.system.domain.SysCache;
import org.junit.Test;
import org.springframework.data.redis.core.RedisTemplate;

import java.lang.reflect.Field;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.*;

public class CacheControllerTest {
    @Test
    public void rejectsUnlistedGroupsAndMismatchedKeysBeforeReadingOrClearing() {
        CacheController controller = new CacheController();
        assertTrue(controller.getCacheKeys("unlisted:").get("code").equals(500));
        assertTrue(controller.clearCacheName("unlisted:").get("code").equals(500));
        assertTrue(controller.clearCacheKey("unlisted:demo").get("code").equals(500));
        assertTrue(controller.getCacheValue(CacheConstants.SYS_DICT_KEY, "unlisted:demo").get("code").equals(500));

        for (String name : Set.of(CacheConstants.LOGIN_TOKEN_KEY, CacheConstants.SYS_CONFIG_KEY,
                CacheConstants.CAPTCHA_CODE_KEY, CacheConstants.REPEAT_SUBMIT_KEY)) {
            SysCache row = (SysCache) controller.getCacheValue(name, name + "sample").get("data");
            assertEquals("受保护的缓存内容", row.getCacheValue());
        }
    }

    @Test
    public void clearAllOnlyCollectsTheGroupsListedInTheConsole() throws Exception {
        Set<String> removed = new HashSet<>();
        RedisTemplate<String, String> redis = new RedisTemplate<String, String>() {
            @Override
            public Set<String> keys(String pattern) {
                assertNotEquals("*", pattern);
                return Set.of(pattern.replace("*", "sample"));
            }

            @Override
            public Long delete(Collection<String> keys) {
                removed.addAll(keys);
                return (long) keys.size();
            }
        };
        CacheController controller = new CacheController();
        Field field = CacheController.class.getDeclaredField("redisTemplate");
        field.setAccessible(true);
        field.set(controller, redis);
        controller.clearCacheAll();
        assertEquals(7, removed.size());
        assertTrue(removed.contains(CacheConstants.SYS_DICT_KEY + "sample"));
        assertTrue(removed.contains(CacheConstants.SYS_CONFIG_KEY + "sample"));
    }
}
