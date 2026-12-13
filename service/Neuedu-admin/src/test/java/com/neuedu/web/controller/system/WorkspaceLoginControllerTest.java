package com.neuedu.web.controller.system;

import com.neuedu.common.core.domain.AjaxResult;
import com.neuedu.common.core.domain.model.LoginBody;
import com.neuedu.common.core.redis.RedisCache;
import com.neuedu.web.service.SysLoginService;
import org.junit.Test;
import org.springframework.http.HttpHeaders;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class WorkspaceLoginControllerTest {
    @Test
    public void grantAndRemovalUseTheExactBrowserSideSessionPath() {
        checkPath("user", "/prod-api", "/prod-api");
        checkPath("merchant", "/prod-api", "/prod-api");
        checkPath("user", "/stage-api", "/stage-api");
        checkPath("merchant", "/dev-api", "/dev-api");
    }

    @Test
    public void oldClientsAndUnknownPrefixesKeepTheNarrowDefaultPath() {
        checkPath("user", null, "/dev-api");
        checkPath("merchant", "/", "/dev-api");
    }

    private void checkPath(String client, String prefix, String expected) {
        WorkspaceLoginController controller = new WorkspaceLoginController(new SysLoginService() {
            @Override
            public String login(String username, String password, String code, String uuid) {
                return "test";
            }
        }, new RedisCache() {
            @Override
            public <T> void setCacheObject(String key, T value, Integer timeout, TimeUnit unit) {
                assertEquals(60, unit.toSeconds(timeout));
            }
        });
        Map<String, String> headers = new HashMap<>();
        headers.put(HttpHeaders.ORIGIN, "http://localhost:18185");
        headers.put("X-Client-Type", client);
        headers.put("X-Workspace-Api", prefix);
        HttpServletRequest request = (HttpServletRequest) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{HttpServletRequest.class}, (instance, method, args) -> {
                    if ("getHeader".equals(method.getName())) return headers.get(args[0]);
                    if ("isSecure".equals(method.getName())) return false;
                    return null;
                });
        Map<String, String> output = new HashMap<>();
        HttpServletResponse response = (HttpServletResponse) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{HttpServletResponse.class}, (instance, method, args) -> {
                    if ("addHeader".equals(method.getName())) output.put((String) args[0], (String) args[1]);
                    return null;
                });
        AjaxResult login = controller.login(new LoginBody(), request, response);
        String path = "Path=" + expected + "/auth/session;";
        String cookie = output.get(HttpHeaders.SET_COOKIE);
        assertTrue(cookie.contains(path));
        assertTrue(cookie.contains("HttpOnly"));
        assertTrue(cookie.contains("SameSite=Strict"));

        output.clear();
        headers.put(HttpHeaders.ORIGIN, "http://localhost:" + ("user".equals(client) ? 18183 : 18184));
        String state = (String) ((Map<?, ?>) login.get("data")).get("state");
        AjaxResult result = controller.exchange(Collections.singletonMap("state", state), request, response);
        assertEquals(401, result.get("code"));
        String removal = output.get(HttpHeaders.SET_COOKIE);
        assertTrue(removal.contains(path));
        assertTrue(removal.contains("Max-Age=0"));
    }
}
