package com.neuedu.system.controller;

import com.neuedu.system.service.IRefundRecordService;
import org.junit.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

public class OrderRefundRequestValidationTest {
    @Test
    public void validatesRefundRequestBeforeReachingTheService() {
        OrderInfoController controller = new OrderInfoController(null);
        assertEquals("订单编号不能为空", controller.applyRefundForUser(42L, null).get("msg"));
        Map<String, Object> request = new HashMap<>();
        request.put("orderNo", "order-1");
        assertEquals("请选择退款原因", controller.applyRefundForUser(42L, request).get("msg"));
        request.put("reason", "测试退款");
        request.put("description", 1);
        assertEquals("退款说明格式不正确", controller.applyRefundForUser(42L, request).get("msg"));
    }

    @Test
    public void passesTheAuthenticatedBuyerAndNoClientSuppliedRefundAmount() throws Exception {
        OrderInfoController controller = new OrderInfoController(null);
        AtomicReference<Object[]> application = new AtomicReference<>();
        IRefundRecordService service = (IRefundRecordService) Proxy.newProxyInstance(
                IRefundRecordService.class.getClassLoader(), new Class<?>[]{IRefundRecordService.class},
                (proxy, method, args) -> {
                    application.set(args);
                    return 1;
                });
        Field field = OrderInfoController.class.getDeclaredField("refundService");
        field.setAccessible(true);
        field.set(controller, service);
        Map<String, Object> request = new HashMap<>();
        request.put("orderNo", "order-1");
        request.put("reason", "少件");
        request.put("description", "少了一件");
        request.put("userId", 7L);
        request.put("refundAmount", 99999);
        assertEquals(200, controller.applyRefundForUser(42L, request).get("code"));
        assertArrayEquals(new Object[]{"order-1", 42L, "少件：少了一件"}, application.get());
    }
}
