package com.neuedu.web.controller.system;

import java.util.List;
import java.util.Collections;
import java.util.Set;
import java.util.HashSet;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;

import com.neuedu.common.core.domain.model.LoginUser;
import com.neuedu.web.service.LoginClient;
import com.neuedu.web.service.SysLoginService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import com.neuedu.common.constant.Constants;
import com.neuedu.common.core.domain.AjaxResult;
import com.neuedu.common.core.domain.entity.SysMenu;
import com.neuedu.common.core.domain.entity.SysUser;
import com.neuedu.common.core.domain.model.LoginBody;
import com.neuedu.common.utils.SecurityUtils;
import com.neuedu.system.service.ISysMenuService;

/**
 * 登录验证
 * 
 * @author neuedu
 */
@RestController
public class SysLoginController
{
    private static final Set<String> LEGACY_COMMERCE_MENUS = new HashSet<>(Arrays.asList(
            "system/product/index", "system/store/index", "system/shop/index", "system/info/index",
            "system/detail/index", "system/productDetail/index", "system/orderDetail/index", "system/record/index"));

    @Autowired
    private SysLoginService loginService;

    @Autowired
    private ISysMenuService menuService;

    /**
     * 登录方法
     * 
     * @param loginBody 登录信息
     * @return 结果
     */
    @PostMapping("/login")
    public AjaxResult login(@RequestBody LoginBody loginBody,
                            @RequestHeader(value = "X-Client-Type", required = false) String clientType)
    {
        if (LoginClient.from(clientType) != LoginClient.PLATFORM) {
            return AjaxResult.error(403, "请从商城或商家账号入口登录");
        }
        AjaxResult ajax = AjaxResult.success();
        // 生成令牌
        String token = loginService.login(loginBody.getUsername(), loginBody.getPassword(), loginBody.getCode(),
                loginBody.getUuid());
        ajax.put(Constants.TOKEN, token);
        return ajax;
    }

    /**
     * 获取用户信息
     * 
     * @return 用户信息
     */
    @GetMapping("getInfo")
    public AjaxResult getInfo()
    {
        LoginUser session = SecurityUtils.getLoginUser();
        LoginClient client = LoginClient.from(session.getClientType());
        SysUser account = session.getUser();
        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("userId", account.getUserId());
        profile.put("userName", account.getUserName());
        profile.put("nickName", account.getNickName());
        profile.put("avatar", account.getAvatar());
        if (client == LoginClient.USER) profile.put("balance", account.getBalance());
        AjaxResult ajax = AjaxResult.success();
        ajax.put("user", profile);
        ajax.put("clientType", client.getKey());
        ajax.put("roles", Collections.singleton(client.getRole()));
        ajax.put("permissions", session.getPermissions());
        return ajax;
    }

    /**
     * 获取路由信息
     * 
     * @return 路由信息
     */
    @PreAuthorize("hasAuthority('admin')")
    @GetMapping("getRouters")
    public AjaxResult getRouters()
    {
        Long userId = SecurityUtils.getUserId();
        List<SysMenu> menus = menuService.selectMenuTreeByUserId(userId);
        removeLegacyCommerceMenus(menus);
        return AjaxResult.success(menuService.buildMenus(menus));
    }
    private void removeLegacyCommerceMenus(List<SysMenu> menus) {
        menus.removeIf(menu -> {
            if (LEGACY_COMMERCE_MENUS.contains(menu.getComponent())) return true;
            List<SysMenu> children = menu.getChildren();
            if (children != null && !children.isEmpty()) {
                removeLegacyCommerceMenus(children);
                return children.isEmpty() && "M".equals(menu.getMenuType());
            }
            return false;
        });
    }
}
