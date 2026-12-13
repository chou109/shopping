package com.neuedu.web.controller.system;

import com.neuedu.common.constant.Constants;
import com.neuedu.common.core.domain.AjaxResult;
import com.neuedu.common.core.domain.model.LoginBody;
import com.neuedu.common.core.redis.RedisCache;
import com.neuedu.common.exception.ServiceException;
import com.neuedu.web.service.LoginClient;
import com.neuedu.web.service.SysLoginService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.WebUtils;

import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class WorkspaceLoginController {
    private static final int GRANT_SECONDS = 60;
    private static final Pattern UUID_PATTERN = Pattern.compile("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}");
    private final SysLoginService loginService;
    private final RedisCache cache;

    @PostMapping("/login")
    public AjaxResult login(@RequestBody LoginBody credentials, HttpServletRequest request, HttpServletResponse response) {
        requireWorkspaceOrigin(request, 18185);
        LoginClient client = storefrontClient(request);
        String token = loginService.login(credentials.getUsername(), credentials.getPassword(),
                credentials.getCode(), credentials.getUuid());
        String state = UUID.randomUUID().toString();
        String grant = UUID.randomUUID().toString();
        cache.setCacheObject(grantKey(client, state, grant), token, GRANT_SECONDS, TimeUnit.SECONDS);
        writeCookie(response, request, client, state, grant, GRANT_SECONDS);
        return AjaxResult.success(Collections.singletonMap("state", state));
    }

    @PostMapping("/session")
    public AjaxResult exchange(@RequestBody Map<String, String> body, HttpServletRequest request,
                               HttpServletResponse response) {
        LoginClient client = storefrontClient(request);
        requireWorkspaceOrigin(request, client == LoginClient.MERCHANT ? 18184 : 18183);
        String state = body.get("state");
        if (state == null || !UUID_PATTERN.matcher(state).matches()) return AjaxResult.error(401, "登录交接已失效");
        Cookie cookie = WebUtils.getCookie(request, cookieName(client, state));
        writeCookie(response, request, client, state, "", 0);
        if (cookie == null || !UUID_PATTERN.matcher(cookie.getValue()).matches()) {
            return AjaxResult.error(401, "登录交接已失效");
        }

        String key = grantKey(client, state, cookie.getValue());
        String token = cache.getCacheObject(key);
        // Deleting the unique key is the atomic redemption gate, including concurrent requests.
        if (token == null || !cache.deleteObject(key)) return AjaxResult.error(401, "登录交接已失效");
        AjaxResult result = AjaxResult.success();
        result.put(Constants.TOKEN, token);
        return result;
    }

    private LoginClient storefrontClient(HttpServletRequest request) {
        LoginClient client = LoginClient.from(request.getHeader("X-Client-Type"));
        if (client != LoginClient.USER && client != LoginClient.MERCHANT) {
            throw new ServiceException("请选择消费者或商家入口");
        }
        return client;
    }

    private void requireWorkspaceOrigin(HttpServletRequest request, int port) {
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        String fetchSite = request.getHeader("Sec-Fetch-Site");
        if ((!originFor("127.0.0.1", port).equals(origin) && !originFor("localhost", port).equals(origin))
                || (fetchSite != null && !"same-origin".equals(fetchSite))) {
            throw new AccessDeniedException("请从对应的本机入口登录");
        }
    }

    private String originFor(String host, int port) {
        return "http://" + host + ":" + port;
    }

    private String grantKey(LoginClient client, String state, String grant) {
        return "shop_login_grant:" + client.getKey() + ":" + state + ":" + grant;
    }

    private String cookieName(LoginClient client, String state) {
        return "EShop-Login-" + client.getKey() + "-" + state;
    }

    private void writeCookie(HttpServletResponse response, HttpServletRequest request, LoginClient client,
                             String state, String value, int maxAge) {
        // 同源代理转发时会移除前缀，只接受项目已有的浏览器入口路径。
        String prefix = request.getHeader("X-Workspace-Api");
        if (!"/prod-api".equals(prefix) && !"/stage-api".equals(prefix)) {
            prefix = "/dev-api";
        }
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(cookieName(client, state), value)
                .path(prefix + "/auth/session").httpOnly(true).secure(request.isSecure())
                .sameSite("Strict").maxAge(maxAge).build().toString());
    }
}
