package com.neuedu.web.controller.system;

import com.neuedu.common.core.domain.AjaxResult;
import com.neuedu.common.core.domain.entity.SysUser;
import com.neuedu.system.service.ISysRoleService;
import com.neuedu.system.service.ISysUserService;
import org.junit.Test;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class SysUserAuthorizationTest {
    @Test
    public void checksScopeAndRemovesCredentialsFromRoleDetails() throws Exception {
        SysUserController controller = new SysUserController();
        List<String> calls = new ArrayList<>();
        inject(controller, "userService", ISysUserService.class, (proxy, method, args) -> {
            calls.add(method.getName());
            if (!method.getName().equals("selectUserById") || !Long.valueOf(8).equals(args[0])) return null;
            SysUser user = new SysUser(8L);
            user.setPassword("test-value");
            return user;
        });
        inject(controller, "roleService", ISysRoleService.class, (proxy, method, args) -> Collections.emptyList());
        AjaxResult response = controller.authRole(8L);
        assertEquals(List.of("checkUserDataScope", "selectUserById"), calls);
        assertNull(((SysUser) response.get("user")).getPassword());
        assertFalse(controller.authRole(9L).containsKey("user"));
    }

    @Test
    public void checksProtectedAccountsBeforeReplacingRoles() throws Exception {
        SysUserController controller = new SysUserController();
        List<String> calls = new ArrayList<>();
        inject(controller, "userService", ISysUserService.class, (proxy, method, args) -> {
            calls.add(method.getName());
            if (method.getName().equals("checkUserAllowed")) {
                assertEquals(Long.valueOf(8), ((SysUser) args[0]).getUserId());
            }
            return null;
        });
        controller.insertAuthRole(8L, new Long[] { 2L });
        assertEquals(List.of("checkUserAllowed", "checkUserDataScope", "insertUserAuth"), calls);
    }

    private void inject(SysUserController controller, String name, Class<?> type, InvocationHandler handler) throws Exception {
        Field field = SysUserController.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(controller, Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, handler));
    }
}
