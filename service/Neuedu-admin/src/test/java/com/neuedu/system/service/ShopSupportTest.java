package com.neuedu.system.service;

import com.neuedu.common.exception.ServiceException;
import com.neuedu.system.domain.Shop;
import com.neuedu.system.mapper.CustomerMessageMapper;
import com.neuedu.system.service.impl.CustomerMessageServiceImpl;
import com.neuedu.system.service.impl.MerchantShopAccess;
import org.junit.Test;
import org.springframework.security.access.AccessDeniedException;

import java.lang.reflect.Proxy;

import static org.junit.Assert.*;

public class ShopSupportTest {
    private final MerchantShopAccess access = new MerchantShopAccess(null) {
        @Override
        public Shop lockShop() {
            Shop shop = new Shop();
            shop.setId(6L);
            return shop;
        }
    };
    private final CustomerMessageMapper messages = (CustomerMessageMapper) Proxy.newProxyInstance(
            CustomerMessageMapper.class.getClassLoader(), new Class<?>[]{CustomerMessageMapper.class},
            (target, method, args) -> {
                assertEquals(6L, args[0]);
                if ("selectShopSessionBuyer".equals(method.getName())) {
                    return "CS_8_SHOP_6".equals(args[1]) ? 8L : null;
                }
                assertEquals("CS_8_SHOP_6", args[1]);
                switch (method.getName()) {
                    case "markShopSessionRead":
                        assertEquals(2, args[2]);
                        assertEquals(15L, args[3]);
                        return 1;
                    case "resolveShopSession": return Long.valueOf(18).equals(args[2]) ? 1 : 0;
                    default: throw new AssertionError(method.getName());
                }
            });
    private final CustomerMessageServiceImpl service =
            new CustomerMessageServiceImpl(messages, null, null, null, access);

    @Test
    public void readingOnlyAcknowledgesDisplayedMessages() {
        assertEquals(1, service.markMerchantSupportRead("CS_8_SHOP_6", 15L));
    }

    @Test(expected = AccessDeniedException.class)
    public void cannotResolveAnotherShop() {
        service.resolveShopConversation("CS_8_SHOP_7", 18L);
    }

    @Test(expected = ServiceException.class)
    public void cannotResolveOldReplyAfterNewMessage() {
        service.resolveShopConversation("CS_8_SHOP_6", 18L);
        service.resolveShopConversation("CS_8_SHOP_6", 17L);
    }
}
