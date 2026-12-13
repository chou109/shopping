package com.neuedu.system.domain;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.Test;

import java.time.Instant;
import java.util.Date;
import java.util.TimeZone;

import static org.junit.Assert.assertEquals;

public class OrderTimeSerializationTest {
    @Test
    public void paymentAndRefundKeepTheActualTimeOfDay() {
        ObjectMapper mapper = new ObjectMapper().setTimeZone(TimeZone.getTimeZone("Asia/Shanghai"));
        OrderInfo order = new OrderInfo();
        order.setPaymentTime(Date.from(Instant.parse("2026-12-13T07:47:35Z")));
        RefundRecord refund = new RefundRecord();
        refund.setRefundTime(Date.from(Instant.parse("2026-12-13T08:01:46Z")));
        order.setRefund(refund);

        assertEquals("2026-12-13 15:47:35", mapper.valueToTree(order).path("paymentTime").asText());
        assertEquals("2026-12-13 16:01:46", mapper.valueToTree(order).path("refund").path("refundTime").asText());
    }
}
