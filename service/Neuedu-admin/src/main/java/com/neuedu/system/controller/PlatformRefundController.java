package com.neuedu.system.controller;

import com.neuedu.common.annotation.Log;
import com.neuedu.common.core.controller.BaseController;
import com.neuedu.common.core.domain.AjaxResult;
import com.neuedu.common.core.page.TableDataInfo;
import com.neuedu.common.enums.BusinessType;
import com.neuedu.system.domain.RefundRecord;
import com.neuedu.system.domain.OrderInfo;
import com.neuedu.system.domain.RefundReview;
import com.neuedu.system.mapper.OrderInfoMapper;
import com.neuedu.system.service.IRefundRecordService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/platform/refunds")
@PreAuthorize("hasAuthority('admin')")
@RequiredArgsConstructor
public class PlatformRefundController extends BaseController {
    private final IRefundRecordService refunds;
    private final OrderInfoMapper orders;

    @GetMapping
    public TableDataInfo list(@RequestParam(required = false) String orderNo,
                              @RequestParam(required = false) Integer status) {
        RefundRecord query = new RefundRecord();
        query.setPlatformOnly(true);
        query.setOrderNo(orderNo);
        query.setRefundStatus(status);
        startPage();
        return getDataTable(refunds.selectRefundRecordList(query));
    }

    @GetMapping("/{refundNo}/order")
    public AjaxResult order(@PathVariable String refundNo) {
        OrderInfo order = orders.selectPlatformRefundOrder(refundNo);
        return order == null ? error("订单不存在或未转交平台") : success(order);
    }

    @PutMapping("/{refundNo}/review")
    @Log(title = "平台售后处理", businessType = BusinessType.UPDATE, isSaveResponseData = false)
    public AjaxResult review(@PathVariable String refundNo, @RequestBody RefundReview review) {
        return toAjax(refunds.processRefund(refundNo, review, null));
    }

    @PutMapping("/{refundNo}/return-instructions")
    @Log(title = "平台退货说明", businessType = BusinessType.UPDATE, isSaveRequestData = false, isSaveResponseData = false)
    public AjaxResult provideReturnInstructions(@PathVariable String refundNo, @RequestBody Map<String, String> body) {
        return toAjax(refunds.provideReturnInstructions(refundNo, body.get("instructions"), null));
    }

    @GetMapping("/unassigned-orders")
    public TableDataInfo unassignedOrders(@RequestParam(required = false) String orderNo) {
        startPage();
        return getDataTable(orders.selectUnassignedPaidOrders(orderNo));
    }

    @PostMapping("/unassigned-orders/{orderNo}")
    @Log(title = "平台归属异常售后", businessType = BusinessType.INSERT, isSaveResponseData = false)
    public AjaxResult openUnassignedRefund(@PathVariable String orderNo, @RequestBody ExceptionRefund body) {
        refunds.openUnassignedRefund(orderNo, body.getReason());
        return success();
    }

    @Data
    public static class ExceptionRefund {
        private String reason;
    }
}
