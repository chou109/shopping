package com.neuedu.web.service;

import com.neuedu.common.core.domain.entity.SysRole;
import com.neuedu.common.core.domain.entity.SysUser;
import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.*;

public class SysLoginServiceAdminClientTest {
    @Test
    public void acceptsEachEnabledRoleOnlyAtItsOwnEntry() {
        for (LoginClient intended : LoginClient.values()) {
            SysUser user = account(role(intended.getRole(), "0"));
            for (LoginClient entry : LoginClient.values()) {
                assertEquals(entry == intended, entry.accepts(user));
            }
        }
    }

    @Test
    public void doesNotUseTheOldAccountTypeOrDisabledRoles() {
        SysUser legacy = account(role("admin", "1"), role("shang", "1"));
        legacy.setUserId(1L);
        assertFalse(LoginClient.PLATFORM.accepts(legacy));
        assertFalse(LoginClient.MERCHANT.accepts(legacy));
        assertNull(LoginClient.from(null));
        assertNull(LoginClient.from("other"));
    }

    @Test
    public void staffWithAnExistingConsumerRoleMustUseTheirStaffEntry() {
        SysUser merchant = account(role("common", "0"), role("shang", "0"));
        assertTrue(LoginClient.MERCHANT.accepts(merchant));
        assertFalse(LoginClient.USER.accepts(merchant));
        SysUser platform = account(role("admin", "0"), role("shang", "0"));
        assertFalse(LoginClient.MERCHANT.accepts(platform));
        platform.setStatus("1");
        assertFalse(LoginClient.PLATFORM.accepts(platform));
    }

    private SysUser account(SysRole... roles) {
        SysUser user = new SysUser();
        user.setStatus("0");
        user.setDelFlag("0");
        user.setRoles(Arrays.asList(roles));
        return user;
    }

    private SysRole role(String key, String status) {
        SysRole role = new SysRole();
        role.setRoleKey(key);
        role.setStatus(status);
        return role;
    }
}
