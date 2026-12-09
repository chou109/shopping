package com.neuedu.system.service.impl;

import com.neuedu.common.exception.ServiceException;
import com.neuedu.common.utils.SecurityUtils;
import com.neuedu.system.domain.Shop;
import com.neuedu.system.mapper.ShopMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MerchantShopAccess {
    private final ShopMapper shops;

    public Shop currentShop() {
        return shops.selectShopByUserId(merchantId());
    }

    public Shop requireShop() {
        Shop shop = currentShop();
        if (shop == null) throw new ServiceException("账号尚未绑定店铺，请联系平台");
        return shop;
    }

    /** Called in the same transaction as the write so a concurrent rebind cannot change its scope. */
    public Shop lockShop() {
        Shop shop = shops.lockShopByUserId(merchantId());
        if (shop == null) throw new ServiceException("账号尚未绑定店铺，请联系平台");
        return shop;
    }

    public Shop lockSellingShop() {
        Shop shop = lockShop();
        if (!Integer.valueOf(1).equals(shop.getStatus())) {
            throw new ServiceException("店铺未营业，暂时无法修改商品");
        }
        return shop;
    }

    private Long merchantId() {
        if (!"merchant".equals(SecurityUtils.getLoginUser().getClientType())) {
            throw new AccessDeniedException("仅商家会话可以管理本店业务");
        }
        return SecurityUtils.getUserId();
    }
}
