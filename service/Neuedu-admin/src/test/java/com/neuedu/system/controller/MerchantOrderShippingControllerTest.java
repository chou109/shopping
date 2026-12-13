package com.neuedu.system.controller;

import com.neuedu.common.core.domain.entity.SysUser;
import com.neuedu.common.core.domain.model.LoginUser;
import com.neuedu.system.domain.OrderInfo;
import com.neuedu.system.domain.Shop;
import com.neuedu.system.service.impl.MerchantShopAccess;
import com.neuedu.common.exception.ServiceException;
import com.neuedu.system.mapper.OrderInfoMapper;
import com.neuedu.system.service.IRefundRecordService;
import com.neuedu.system.service.impl.OrderInfoServiceImpl;
import org.junit.After;
import org.junit.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

public class MerchantOrderShippingControllerTest {
    @After
    public void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    public void pendingTasksUseOnlyTheSignedInShopAndRejectUnboundMerchants() {
        Shop shop = new Shop();
        shop.setId(6L);
        AtomicReference<Shop> current = new AtomicReference<>(shop);
        MerchantShopAccess access = new MerchantShopAccess(null) {
            @Override public Shop currentShop() { return current.get(); }
        };
        OrderInfoMapper mapper = (OrderInfoMapper) Proxy.newProxyInstance(OrderInfoMapper.class.getClassLoader(),
                new Class<?>[]{OrderInfoMapper.class}, (target, method, args) -> {
                    assertEquals("selectMerchantPending", method.getName());
                    assertArrayEquals(new Object[]{6L}, args);
                    return Collections.singletonMap("orders", 2L);
                });
        MerchantFulfillmentController controller = new MerchantFulfillmentController(access, null, mapper, null);
        assertEquals(Collections.singletonMap("orders", 2L), controller.pending().get("data"));
        current.set(null);
        try {
            controller.pending();
            fail("Expected an unbound merchant to be denied");
        } catch (ServiceException expected) {
            assertTrue(expected.getMessage().contains("未绑定店铺"));
        }
    }

    @Test
    public void cannotShipAnotherStoresOrder() throws Exception {
        AtomicReference<OrderInfo> update = new AtomicReference<>();
        OrderInfoServiceImpl service = service(false, false, update);
        try {
            service.shipOrder("order-1", "测试速递", "TRACK1001", 9L);
            fail("Expected the cross-shop shipment to be denied");
        } catch (AccessDeniedException expected) {
            assertNull(update.get());
        }
    }

    @Test
    public void blocksShipmentDuringRefundAndSavesTrackingAfterClearance() throws Exception {
        AtomicReference<OrderInfo> update = new AtomicReference<>();
        try {
            service(true, true, update).shipOrder("order-1", "测试速递", "TRACK1001", 8L);
            fail("Expected a pending refund to hold the shipment");
        } catch (RuntimeException expected) {
            assertTrue(expected.getMessage().contains("售后"));
            assertNull(update.get());
        }
        assertEquals(1, service(true, false, update).shipOrder("order-1", "测试速递", "TRACK1001", 8L));
        assertEquals(Integer.valueOf(30), update.get().getStatus());
        assertEquals("TRACK1001", update.get().getTrackingNo());
        assertEquals("测试速递", update.get().getShippingCompany());
    }

    private OrderInfoServiceImpl service(boolean owned, boolean pending, AtomicReference<OrderInfo> update) throws Exception {
        SysUser user = new SysUser(6L);
        LoginUser principal = new LoginUser(6L, null, user, Collections.emptySet());
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal, null));
        OrderInfo order = new OrderInfo();
        order.setId(5L);
        order.setStatus(20);
        OrderInfoMapper orders = (OrderInfoMapper) Proxy.newProxyInstance(OrderInfoMapper.class.getClassLoader(),
                new Class<?>[]{OrderInfoMapper.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "selectShopOrder": return owned && Long.valueOf(8L).equals(args[1]) ? order : null;
                        case "lockOrderForFulfillment": return order;
                        case "updateOrderInfo": update.set((OrderInfo) args[0]); return 1;
                        default: throw new AssertionError(method.getName());
                    }
                });
        IRefundRecordService refunds = (IRefundRecordService) Proxy.newProxyInstance(IRefundRecordService.class.getClassLoader(),
                new Class<?>[]{IRefundRecordService.class}, (proxy, method, args) -> pending);
        OrderInfoServiceImpl service = new OrderInfoServiceImpl();
        for (String name : new String[]{"orderInfoMapper", "refundRecordService"}) {
            Field field = OrderInfoServiceImpl.class.getDeclaredField(name);
            field.setAccessible(true);
            field.set(service, "orderInfoMapper".equals(name) ? orders : refunds);
        }
        return service;
    }
}
