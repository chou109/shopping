package com.neuedu.system.service;

import com.neuedu.common.exception.ServiceException;
import com.neuedu.system.domain.Shop;
import com.neuedu.system.mapper.ProductMapper;
import com.neuedu.system.service.impl.MerchantProductService;
import com.neuedu.system.service.impl.MerchantShopAccess;
import org.junit.Test;
import org.springframework.security.access.AccessDeniedException;

import java.lang.reflect.Proxy;

import static org.junit.Assert.*;

public class MerchantProductStockTest {
    private long stock = 10;
    private final MerchantShopAccess access = new MerchantShopAccess(null) {
        @Override
        public Shop lockSellingShop() {
            Shop shop = new Shop();
            shop.setId(6L);
            return shop;
        }
    };
    private final ProductMapper mapper = (ProductMapper) Proxy.newProxyInstance(
            ProductMapper.class.getClassLoader(), new Class<?>[]{ProductMapper.class}, (proxy, method, args) -> {
                assertEquals("lockShopProductStock", method.getName());
                assertEquals(6L, args[0]);
                return Long.valueOf(8).equals(args[1]) ? stock : null;
            });
    private final IProductService products = (IProductService) Proxy.newProxyInstance(
            IProductService.class.getClassLoader(), new Class<?>[]{IProductService.class}, (proxy, method, args) -> {
                assertEquals("updateProductStock", method.getName());
                assertEquals(8L, args[0]);
                stock += (Long) args[1];
                return 1;
            });
    private final MerchantProductService service = new MerchantProductService(access, products, null, mapper, null);

    private void assertThrows(Class<? extends RuntimeException> type, Runnable action) {
        try {
            action.run();
            fail("Expected " + type.getSimpleName());
        } catch (RuntimeException error) {
            assertTrue(type.isInstance(error));
        }
    }

    @Test
    public void staleConfirmationDoesNotApplyAgain() {
        MerchantProductService.StockChange change = service.adjustStock(8L, 5L, 10L);
        assertEquals(10, change.getBefore());
        assertEquals(5, change.getQuantity());
        assertEquals(15, change.getAfter());
        assertThrows(ServiceException.class, () -> service.adjustStock(8L, 5L, 10L));
        assertEquals(15, stock);
        assertEquals(13, service.adjustStock(8L, -2L, null).getAfter());
    }

    @Test
    public void cannotChangeAnotherShopOrSendInvalidQuantity() {
        assertThrows(AccessDeniedException.class, () -> service.adjustStock(9L, 5L, 10L));
        assertThrows(ServiceException.class, () -> service.adjustStock(8L, 0L, 10L));
        assertThrows(ServiceException.class, () -> service.adjustStock(8L, Long.MIN_VALUE, 10L));
        assertEquals(10, stock);
    }
}
