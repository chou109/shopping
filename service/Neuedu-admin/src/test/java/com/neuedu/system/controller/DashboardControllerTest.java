package com.neuedu.system.controller;

import com.neuedu.common.exception.ServiceException;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.Test;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.*;

public class DashboardControllerTest {
    @Test
    public void salesExcludeUnpaidCancelledAndRefundedOrders() throws Exception {
        Configuration config = new Configuration();
        String path = "mapper/system/DashboardMapper.xml";
        try (InputStream xml = getClass().getClassLoader().getResourceAsStream(path)) {
            new XMLMapperBuilder(xml, config, path, config.getSqlFragments()).parse();
        }
        String namespace = "com.neuedu.system.mapper.DashboardMapper.";
        String sql = config.getMappedStatement(namespace + "orderRows", false)
                .getBoundSql(Collections.singletonMap("group", "sales")).getSql().toLowerCase();
        assertTrue(sql.contains("oi.status in (20, 30, 40, 50) and oi.refund_time is null"));
        assertFalse(sql.contains("receive_phone") || sql.contains("address") || sql.contains("oi.*"));
        assertTrue(config.getMappedStatement(namespace + "salesTrend", false).getBoundSql(null)
                .getSql().contains("oi.status in (20, 30, 40, 50) and oi.refund_time is null"));
    }

    @Test
    public void trendFillsMissingDaysWithoutShiftingOrdersToThePreviousDay() {
        Map<String, Object> data = new HashMap<>();
        data.put("saleDate", "2026-12-01");
        data.put("amount", new BigDecimal("89.50"));
        data.put("orders", 2);
        Map<String, Object> trend = DashboardController.salesTrend(LocalDate.of(2026, 11, 30), 3,
                Collections.singletonList(data));
        assertEquals(Arrays.asList("2026-11-30", "2026-12-01", "2026-12-02"), trend.get("dates"));
        assertEquals(Arrays.asList(0, 2, 0), trend.get("orderCounts"));
        assertEquals(Arrays.asList(BigDecimal.ZERO, data.get("amount"), BigDecimal.ZERO), trend.get("amounts"));
    }

    @Test(expected = ServiceException.class)
    public void invalidOrderFilterCannotSilentlyReturnAllOrders() {
        new DashboardController(null, null, null).orders("unknown", null, null, null);
    }

    @Test(expected = ServiceException.class)
    public void rejectsOverlongDrillDown() {
        LocalDate day = LocalDate.of(2026, 12, 1);
        new DashboardController(null, null, null).orders("sales", day, day.plusDays(30), null);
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
