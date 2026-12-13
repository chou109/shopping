package com.neuedu.system.service.impl;

import com.neuedu.common.exception.ServiceException;
import com.neuedu.common.utils.SecurityUtils;
import com.neuedu.system.domain.Shop;
import com.neuedu.system.mapper.ShopMapper;
import com.neuedu.system.service.ISysUserService;
import com.neuedu.web.service.LoginClient;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PlatformShopService {
    private final ShopMapper shops;
    private final ISysUserService users;

    @Transactional
    public Map<String, Object> bind(Long shopId, Long userId, Long previousOwnerId, String reason) {
        if (reason == null || reason.trim().isEmpty() || reason.length() > 200) {
            throw new ServiceException("请填写 200 字以内的绑定原因");
        }
        Shop shop = shops.lockShopById(shopId);
        if (shop == null) throw new ServiceException("店铺不存在");
        if (previousOwnerId != null && !previousOwnerId.equals(shop.getUserId())) {
            throw new ServiceException("店铺归属已变化，请刷新后核对原店主");
        }
        if (userId == null || !LoginClient.MERCHANT.accepts(users.selectUserById(userId))) {
            throw new ServiceException("请选择已启用的商家账号");
        }
        if (!userId.equals(shop.getUserId())) {
            try {
                shops.bindOwner(shopId, userId, SecurityUtils.getUserId());
            } catch (DuplicateKeyException ignored) {
                throw new ServiceException("该商家账号已绑定其他店铺");
            }
        }
        Map<String, Object> change = new LinkedHashMap<>();
        change.put("shopId", shopId);
        change.put("previousOwnerId", shop.getUserId());
        change.put("ownerId", userId);
        return change;
    }
}
