package com.neuedu.system.controller;

import com.neuedu.common.annotation.Log;
import com.neuedu.common.core.controller.BaseController;
import com.neuedu.common.core.domain.AjaxResult;
import com.neuedu.common.core.page.TableDataInfo;
import com.neuedu.common.enums.BusinessType;
import com.neuedu.system.domain.OrderInfo;
import com.neuedu.system.domain.RefundRecord;
import com.neuedu.system.domain.RefundReview;
import com.neuedu.system.mapper.OrderInfoMapper;
import com.neuedu.system.service.IRefundRecordService;
import com.neuedu.system.service.impl.MerchantFulfillmentService;
import com.neuedu.system.service.impl.MerchantShopAccess;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Collections;

@RestController
@RequestMapping("/merchant")
@PreAuthorize("hasAuthority('merchant')")
@RequiredArgsConstructor
public class MerchantFulfillmentController extends BaseController {
    private final MerchantShopAccess shopAccess;
    private final MerchantFulfillmentService fulfillment;
    private final OrderInfoMapper orders;
    private final IRefundRecordService refunds;

    @GetMapping("/pending")
    public AjaxResult pending() {
        return success(orders.selectMerchantPending(shopAccess.requireShop().getId()));
    }

    @GetMapping("/orders")
    public TableDataInfo orders(@RequestParam(required = false) String orderNo,
                                @RequestParam(required = false) Integer status,
                                @RequestParam(defaultValue = "false") boolean pendingOnly) {
        OrderInfo query = new OrderInfo();
        query.setShopId(shopAccess.requireShop().getId());
        query.setOrderNo(orderNo);
        query.setStatus(status);
        query.getParams().put("pendingOnly", pendingOnly);
        startPage();
        return getDataTable(orders.selectMerchantOrderList(query));
    }

    @GetMapping("/orders/{orderNo}")
    public AjaxResult order(@PathVariable String orderNo) {
        return success(fulfillment.detail(orderNo));
    }

    @GetMapping("/shipping-carriers")
    public AjaxResult carriers() {
        return success(fulfillment.shippingCarriers());
    }

    @PutMapping("/orders/{orderNo}/ship")
    @Log(title = "商家发货", businessType = BusinessType.UPDATE, isSaveResponseData = false)
    public AjaxResult ship(@PathVariable String orderNo, @RequestBody Shipping shipping) {
        return success(Collections.singletonMap("trackingNo", fulfillment.ship(orderNo, shipping.getCompany())));
    }

    @GetMapping("/refunds")
    public TableDataInfo refunds(@RequestParam(required = false) String orderNo,
                                 @RequestParam(required = false) Integer status,
                                @RequestParam(defaultValue = "false") boolean pendingOnly) {
        RefundRecord query = new RefundRecord();
        query.setShopId(shopAccess.requireShop().getId());
        query.setOrderNo(orderNo);
        query.setRefundStatus(status);
        query.getParams().put("pendingOnly", pendingOnly);
        startPage();
        return getDataTable(refunds.selectRefundRecordList(query));
    }

    @PutMapping("/refunds/{refundNo}/review")
    @Log(title = "商家售后审核", businessType = BusinessType.UPDATE, isSaveResponseData = false)
    public AjaxResult review(@PathVariable String refundNo, @RequestBody RefundReview review) {
        return toAjax(fulfillment.review(refundNo, review));
    }

    @PutMapping("/refunds/{refundNo}/return-instructions")
    @Log(title = "商家退货说明", businessType = BusinessType.UPDATE, isSaveRequestData = false, isSaveResponseData = false)
    public AjaxResult provideReturnInstructions(@PathVariable String refundNo, @RequestBody Map<String, String> body) {
        return toAjax(fulfillment.provideReturnInstructions(refundNo, body.get("instructions")));
    }

    @Data
    public static class Shipping {
        private String company;
    }
}
