package com.neuedu.system.service.impl;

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

@Service
@RequiredArgsConstructor
public class MerchantFulfillmentService {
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

    @Transactional
    public int ship(String orderNo, String carrier, String trackingNo) {
        return orderService.shipOrder(orderNo, carrier, trackingNo, shopAccess.lockShop().getId());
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
