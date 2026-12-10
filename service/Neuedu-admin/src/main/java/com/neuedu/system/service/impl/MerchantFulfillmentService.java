package com.neuedu.system.service.impl;

import com.neuedu.common.exception.ServiceException;
import com.neuedu.system.domain.OrderDetail;
import com.neuedu.system.domain.OrderInfo;
import com.neuedu.system.domain.RefundReview;
import com.neuedu.system.mapper.OrderInfoMapper;
import com.neuedu.system.service.IOrderDetailService;
import com.neuedu.system.service.IOrderInfoService;
import com.neuedu.system.service.IRefundRecordService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MerchantFulfillmentService {
    private static final List<String> CARRIERS = Collections.unmodifiableList(Arrays.asList(
            "顺丰速运", "京东物流", "中国邮政 EMS", "中通快递", "圆通速递", "韵达快递", "申通快递", "极兔速递"));
    private final MerchantShopAccess shopAccess;
    private final OrderInfoMapper orders;
    private final IOrderDetailService details;
    private final IOrderInfoService orderService;
    private final IRefundRecordService refundService;

    public OrderInfo detail(String orderNo) {
        OrderInfo order = orders.selectShopOrder(orderNo, shopAccess.requireShop().getId());
        if (order == null) throw new AccessDeniedException("订单不存在或不属于本店");
        order.setUser(null);
        order.setAddress(null);
        List<OrderDetail> lines = details.selectOrderDetailByOrderNo(orderNo);
        lines.forEach(line -> line.setProduct(null));
        order.setOrderDetails(lines);
        return order;
    }

    public List<String> shippingCarriers() {
        return CARRIERS;
    }

    @Transactional
    public String ship(String orderNo, String carrier) {
        if (!CARRIERS.contains(carrier)) throw new ServiceException("请选择列表中的物流公司");
        String trackingNo = "SIM-" + UUID.randomUUID().toString().replace("-", "");
        if (orderService.shipOrder(orderNo, carrier, trackingNo, shopAccess.lockShop().getId()) != 1) {
            throw new ServiceException("订单发货失败，请刷新后重试");
        }
        return trackingNo;
    }

    @Transactional
    public int review(String refundNo, RefundReview review) {
        return refundService.processRefund(refundNo, review, shopAccess.lockShop().getId());
    }

    @Transactional
    public int provideReturnInstructions(String refundNo, String instructions) {
        return refundService.provideReturnInstructions(refundNo, instructions, shopAccess.lockShop().getId());
    }
}
