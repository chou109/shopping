package com.neuedu.system.controller;

import com.neuedu.system.domain.OrderInfo;
import org.junit.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Date;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class DashboardControllerTest {
    @Test
    public void salesExcludeUnpaidCancelledAndRefundedOrders() {
        OrderInfo refund = order(60);
        refund.setRefundTime(new Date());
        assertEquals(new BigDecimal("240.00"), DashboardController.totalSales(Arrays.asList(
                order(10), order(20), order(30), order(40), order(50), order(60), refund)));
    }

    private OrderInfo order(int status) {
        OrderInfo order = new OrderInfo();
        order.setStatus(status);
        order.setPayment(new BigDecimal("60.00"));
        return order;
    }

    @Test
    public void statsCardsDoNotExposeUncalculatedTrendPercentages() {
        Map<String, Object> card = DashboardController.createStatsCard(
                "总商品数", "12", "ShoppingCart", "linear-gradient(135deg, #1890ff, #36cfc9)");

        assertEquals("总商品数", card.get("title"));
        assertEquals("12", card.get("value"));
        assertEquals("ShoppingCart", card.get("icon"));
        assertEquals("linear-gradient(135deg, #1890ff, #36cfc9)", card.get("color"));
        assertFalse(card.containsKey("trend"));
    }
}
