package com.neuedu.system.demoai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.neuedu.common.exception.ServiceException;
import com.neuedu.system.demoai.BusinessReviewController.Review;
import com.neuedu.system.demoai.assistant.GogoAssistantService;
import com.neuedu.system.mapper.DashboardMapper;
import org.junit.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.junit.Assert.*;

public class BusinessReviewControllerTest {
    private final List<Map<String, Object>> rows = new ArrayList<>();
    private Object input;
    private String prompt;
    private String answer = "先核对退款明细，再看成交订单。";

    private final DashboardMapper dashboard = (DashboardMapper) Proxy.newProxyInstance(DashboardMapper.class.getClassLoader(),
            new Class[]{DashboardMapper.class}, (proxy, method, args) -> {
                assertEquals("reviewPeriods", method.getName());
                long days = ChronoUnit.DAYS.between((LocalDate) args[0], (LocalDate) args[1]);
                assertEquals(days - 1, ChronoUnit.DAYS.between((LocalDate) args[1], (LocalDate) args[2]));
                return rows;
            });
    private final BusinessReviewController controller = new BusinessReviewController(dashboard,
            new GogoAssistantService(new ObjectMapper(), null, null, null, null) {
                @Override public String draft(String task, Object facts, int maxChars) {
                    prompt = task;
                    input = facts;
                    if (answer == null) throw new ServiceException("内部信息");
                    return answer;
                }
            });

    private Map<String, Object> totals(String period, String amount, int orders, int paid, int refunds) {
        Map<String, Object> result = new HashMap<>();
        result.put("periodName", period);
        result.put("sales", new BigDecimal(amount));
        result.put("orders", orders);
        result.put("paidOrders", paid);
        result.put("refunds", refunds);
        result.put("private", "不可发送");
        return result;
    }

    @Test
    public void sendsDirectionsOnlyAndReturnsExactTotals() {
        rows.add(totals("previous", "1020.00", 8, 4, 1));
        rows.add(totals("current", "564.50", 9, 4, 2));
        Review result = (Review) controller.review(7).get("data");
        assertEquals(answer, result.getNote());
        assertEquals(new BigDecimal("564.50"), result.getCurrent().getSales());
        assertEquals(8, result.getPrevious().getOrders());
        assertEquals(LocalDate.parse(result.getCurrent().getStart()).minusDays(1).toString(), result.getPrevious().getEnd());
        assertEquals("{销售额=减少, 全部订单数=增加, 计入销售额的订单数=持平, 已退款订单数=增加}", input.toString());
        assertTrue(prompt.contains("已退款订单增加"));
        assertFalse(prompt.contains("564.50"));
    }

    @Test
    public void checksLostConversionsFirstAndSkipsEmptyCurrentPeriod() {
        rows.add(totals("previous", "20.00", 4, 3, 0));
        Review result = (Review) controller.review(7).get("data");
        assertNull(prompt);
        assertTrue(result.getNotice().contains("本期还没有订单"));
        rows.add(totals("current", "12.00", 6, 2, 1));
        controller.review(7);
        assertTrue(prompt.contains("下单增加但成交减少"));
    }

    @Test
    public void handlesMissingPeriodWithoutInventingRatio() {
        rows.add(totals("current", "4.92", 2, 1, 0));
        Review result = (Review) controller.review(30).get("data");
        assertEquals(0, result.getPrevious().getOrders());
        assertEquals(29, ChronoUnit.DAYS.between(LocalDate.parse(result.getCurrent().getStart()), LocalDate.parse(result.getCurrent().getEnd())));
        assertTrue(input.toString().contains("上期为零，本期有记录"));
        assertTrue(input.toString().contains("两期均为零"));
    }

    @Test
    public void invalidRangeAndEmptyDataDoNotCallModel() {
        assertEquals(500, controller.review(90).get("code"));
        Review result = (Review) controller.review(7).get("data");
        assertNull(input);
        assertNull(result.getNote());
        assertTrue(result.getNotice().contains("没有订单"));
    }

    @Test
    public void fallsBackToVerifiedDataOnOutageOrInventedFigures() {
        rows.add(totals("current", "0.00", 2, 0, 1));
        for (String text : new String[]{null, "上涨了30%", "销售额增加２００元", "上期为零", "查看退款金额"}) {
            answer = text;
            Review result = (Review) controller.review(30).get("data");
            assertEquals(1, result.getCurrent().getRefunds());
            assertNull(result.getNote());
            assertFalse(result.getNotice().contains("内部信息"));
        }
    }
}
