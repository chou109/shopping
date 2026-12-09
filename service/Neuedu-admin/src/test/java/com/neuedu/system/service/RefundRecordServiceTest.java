package com.neuedu.system.service;

import com.neuedu.common.core.domain.entity.SysUser;
import com.neuedu.common.core.domain.model.LoginUser;
import com.neuedu.system.domain.OrderDetail;
import com.neuedu.system.domain.OrderInfo;
import com.neuedu.system.domain.RefundRecord;
import com.neuedu.system.domain.RefundReview;
import com.neuedu.system.mapper.OrderInfoMapper;
import com.neuedu.system.mapper.ProductMapper;
import com.neuedu.system.mapper.RefundRecordMapper;
import com.neuedu.system.mapper.SysUserMapper;
import com.neuedu.system.service.impl.RefundRecordServiceImpl;
import org.junit.After;
import org.junit.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.Date;

import static org.junit.Assert.*;

public class RefundRecordServiceTest {
    @After
    public void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    public void appliesWithoutCreditingBalanceAndRejectsRepeatApplication() throws Exception {
        Fixture fixture = new Fixture();
        assertEquals(1, fixture.service.applyRefund("order-1", 42L, "买错商品"));
        assertEquals(Integer.valueOf(1), fixture.refund.getRefundStatus());
        assertEquals(fixture.order.getPayment(), fixture.refund.getRefundAmount());
        assertEquals(0, fixture.credits);
        assertEquals(0, fixture.restores);
        rejects(() -> fixture.service.applyRefund("order-1", 42L, "再次提交"), "已有退款申请");
        rejects(() -> fixture.service.applyRefund("order-1", 41L, "其他用户"), "不属于");
    }

    @Test
    public void creditsAndRestoresOnlyOnceAfterMerchantApproval() throws Exception {
        Fixture fixture = new Fixture();
        fixture.service.applyRefund("order-1", 42L, "买错商品");
        assertEquals(1, fixture.review(3, "同意", false, 8L));
        assertEquals(1, fixture.credits);
        assertEquals(1, fixture.restores);
        assertEquals(Integer.valueOf(60), fixture.order.getStatus());
        rejects(() -> fixture.review(3, "重复处理", false, 8L), "已变化");
        assertEquals(1, fixture.credits);
        assertEquals(1, fixture.restores);
    }

    @Test
    public void onlyPlatformMayDecideAnEscalatedReturnAndMustConfirmGoodsWereReturned() throws Exception {
        Fixture fixture = new Fixture();
        fixture.order.setStatus(30);
        fixture.service.applyRefund("order-1", 42L, "商品与描述不符");
        String number = fixture.refund.getRefundNo();
        fixture.refund.setReturnRequired(true);
        rejects(() -> fixture.review(3, "未经申请", true, null), "不在当前处理范围");
        rejects(() -> fixture.review(3, "跨店", true, 7L), "不在当前处理范围");
        assertEquals(1, fixture.review(5, "未收到退货", false, 8L));
        fixture.service.requestPlatform("order-1", 42L);
        rejects(() -> fixture.review(3, "商家重复处理", true, 8L), "已转交");
        rejects(() -> fixture.review(3, "同意", false, null), "实物退回");
        rejects(() -> fixture.review(3, "同意", true, null), "登记退货物流");
        rejects(() -> fixture.service.provideReturnInstructions(number, "收件信息", 8L), "已转交");
        assertEquals(1, fixture.service.provideReturnInstructions(number, "收件信息", null));
        rejects(() -> fixture.service.recordReturnShipment("order-1", 41L, "测试物流", "RETURN-009"), "不属于");
        assertEquals(1, fixture.service.recordReturnShipment("order-1", 42L, "测试物流", "RETURN-009"));
        rejects(() -> fixture.service.provideReturnInstructions(number, "其他地址", null), "无法修改");
        RefundReview stale = new RefundReview();
        stale.setStatus(3);
        stale.setOpinion("已核实退货");
        stale.setReturned(true);
        stale.setReturnCarrier("测试物流");
        stale.setReturnTrackingNo("RETURN-008");
        rejects(() -> fixture.service.processRefund(number, stale, null), "退货物流已变化");
        assertEquals(0, fixture.credits);
        assertEquals(1, fixture.review(3, "已核实退货", true, null));
        assertEquals(1, fixture.credits);
    }

    @Test
    public void platformCanTakeOverOnlyUnassignedPaidOrders() throws Exception {
        Fixture fixture = new Fixture();
        rejects(() -> fixture.service.openUnassignedRefund("order-1", "处理历史订单"), "归属异常");
        fixture.shopId = null;
        fixture.service.openUnassignedRefund("order-1", "处理历史跨店订单");
        assertEquals(42L, fixture.refund.getUserId().longValue());
        assertEquals(12L, fixture.refund.getCreateUser().longValue());
        assertNotNull(fixture.refund.getPlatformRequestedAt());
        assertEquals(0, fixture.credits);
        fixture.review(3, "已核实未发货", false, null);
        assertEquals(1, fixture.credits);
        assertEquals(1, fixture.restores);
    }

    private static void rejects(Runnable action, String expected) {
        try {
            action.run();
            fail("Expected refusal: " + expected);
        } catch (RuntimeException rejected) {
            assertTrue(rejected.getMessage(), rejected.getMessage().contains(expected));
        }
    }

    private static class Fixture {
        final RefundRecordServiceImpl service = new RefundRecordServiceImpl();
        final OrderInfo order = new OrderInfo();
        Long shopId = 8L;
        RefundRecord refund;
        int credits;
        int restores;

        Fixture() throws Exception {
            LoginUser session = new LoginUser(12L, null, new SysUser(12L), Collections.emptySet());
            SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(session, null));
            order.setId(9L);
            order.setOrderNo("order-1");
            order.setUserId(42L);
            order.setStatus(20);
            order.setPaymentType(4);
            order.setPayment(new BigDecimal("12.60"));
            OrderDetail line = new OrderDetail();
            line.setProductId(5L);
            line.setProductName("【盲盒】主题收纳盒");
            line.setQuantity(2L);
            inject("orders", OrderInfoMapper.class, (method, args) -> {
                switch (method) {
                    case "lockOrderForFulfillment": return order;
                    case "selectShopOrder": return args[1].equals(shopId) ? order : null;
                    case "selectFulfillmentShopId": return shopId;
                    case "updateOrderInfo":
                        OrderInfo update = (OrderInfo) args[0];
                        order.setStatus(update.getStatus());
                        order.setRefundTime(update.getRefundTime());
                        assertEquals(order.getPayment(), update.getRefundAmount());
                        return 1;
                    default: throw new AssertionError(method);
                }
            });
            inject("refundRecordMapper", RefundRecordMapper.class, (method, args) -> {
                switch (method) {
                    case "selectRefundRecordByRefundNo":
                    case "selectLatestForOrder": return refund;
                    case "insertRefundRecord": refund = (RefundRecord) args[0]; return 1;
                    case "transitionRefundStatus": refund.setRefundStatus((Integer) args[1]); return 1;
                    case "requestPlatform": refund.setPlatformRequestedAt(new Date()); refund.setRefundStatus(2); return 1;
                    case "saveReturnInstructions": refund.setReturnInstructions((String) args[1]); return 1;
                    case "saveReturnShipment":
                        refund.setReturnCarrier((String) args[1]);
                        refund.setReturnTrackingNo((String) args[2]);
                        return 1;
                    default: throw new AssertionError(method);
                }
            });
            inject("details", IOrderDetailService.class, (method, args) -> Collections.singletonList(line));
            inject("productMapper", ProductMapper.class, (method, args) -> {
                assertEquals("existsIncludingArchived", method);
                return true;
            });
            inject("productService", IProductService.class, (method, args) -> {
                assertEquals("restoreProductStock", method);
                assertArrayEquals(new Object[]{5L, 2L}, args);
                restores++;
                return null;
            });
            inject("users", SysUserMapper.class, (method, args) -> {
                assertEquals("creditRefundBalance", method);
                assertArrayEquals(new Object[]{42L, new BigDecimal("12.60")}, args);
                credits++;
                return 1;
            });
        }

        private int review(int status, String opinion, boolean returned, Long shopId) {
            RefundReview request = new RefundReview();
            request.setStatus(status);
            request.setOpinion(opinion);
            request.setReturned(returned);
            request.setReturnCarrier(refund.getReturnCarrier());
            request.setReturnTrackingNo(refund.getReturnTrackingNo());
            return service.processRefund(refund.getRefundNo(), request, shopId);
        }

        private void inject(String name, Class<?> type, Invocation method) throws Exception {
            Field field = RefundRecordServiceImpl.class.getDeclaredField(name);
            field.setAccessible(true);
            field.set(service, Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                    (proxy, invoked, args) -> method.call(invoked.getName(), args)));
        }
    }

    @FunctionalInterface
    private interface Invocation {
        Object call(String name, Object[] args);
    }
}
