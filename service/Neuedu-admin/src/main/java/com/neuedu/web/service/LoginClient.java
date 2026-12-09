package com.neuedu.web.service;

import com.neuedu.common.core.domain.entity.SysUser;

import java.util.Arrays;

/** Entry points bound to the server-side login session. */
public enum LoginClient {
    USER("user", "common", "请选择与账号角色一致的登录入口"),
    MERCHANT("merchant", "shang", "该账号没有启用的商家角色"),
    PLATFORM("admin", "admin", "该账号没有启用的平台管理员角色");

    private final String key;
    private final String role;
    private final String mismatchMessage;

    LoginClient(String key, String role, String mismatchMessage) {
        this.key = key;
        this.role = role;
        this.mismatchMessage = mismatchMessage;
    }

    public static LoginClient from(String key) {
        return Arrays.stream(values()).filter(client -> client.key.equals(key)).findFirst().orElse(null);
    }

    public String getKey() {
        return key;
    }

    public String getRole() {
        return role;
    }

    public String getMismatchMessage() {
        return mismatchMessage;
    }

    public boolean accepts(SysUser user) {
        if (user == null || !"0".equals(user.getStatus()) || !"0".equals(user.getDelFlag())
                || !hasEnabledRole(user, role)) {
            return false;
        }
        if (this == PLATFORM) return true;
        return !hasEnabledRole(user, PLATFORM.role)
                && (this == MERCHANT || !hasEnabledRole(user, MERCHANT.role));
    }

    private static boolean hasEnabledRole(SysUser user, String key) {
        return user.getRoles() != null && user.getRoles().stream()
                .anyMatch(role -> key.equals(role.getRoleKey()) && "0".equals(role.getStatus()));
    }
}
