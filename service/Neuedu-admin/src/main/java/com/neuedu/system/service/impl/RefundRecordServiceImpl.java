package com.neuedu.system.service.impl;
import com.neuedu.system.constants.OrderStatusConstants;
import com.neuedu.system.domain.OrderInfo;
import com.neuedu.system.domain.OrderDetail;
import com.neuedu.system.domain.RefundReview;
import com.neuedu.system.service.IOrderDetailService;
import com.neuedu.system.mapper.OrderInfoMapper;
import com.neuedu.system.mapper.ProductMapper;
import com.neuedu.common.exception.ServiceException;
import com.neuedu.common.utils.SecurityUtils;
import org.springframework.security.access.AccessDeniedException;
import com.neuedu.system.service.IProductService;

import java.util.Calendar;
import java.util.Collections;
import java.util.Objects;
import java.util.UUID;
import java.util.List;
import java.util.Date;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.neuedu.common.utils.DateUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.neuedu.system.mapper.RefundRecordMapper;
import com.neuedu.system.domain.RefundRecord;
import com.neuedu.system.service.IRefundRecordService;
import org.springframework.transaction.annotation.Transactional;


/**
 * 退款记录Service业务层处理
 * 
 * @author ruoyi
 * @date 2025-12-16
 */
@Service
public class RefundRecordServiceImpl extends ServiceImpl<RefundRecordMapper, RefundRecord> implements IRefundRecordService
{
    @Autowired
    private RefundRecordMapper refundRecordMapper;

    @Autowired
    private OrderInfoMapper orders;

    @Autowired
    private IOrderDetailService details;

    @Autowired
    private com.neuedu.system.mapper.SysUserMapper users;

    @Autowired
    private IProductService productService;

    @Autowired
    private ProductMapper productMapper;

    /**
     * 查询退款记录
     * 
     * @param id 退款记录主键
     * @return 退款记录
     */
    @Override
    public RefundRecord selectRefundRecordById(Long id)
    {
        return refundRecordMapper.selectRefundRecordById(id);
    }

    /**
     * 查询退款记录列表
     * 
     * @param refundRecord 退款记录
     * @return 退款记录
     */
    @Override
    public List<RefundRecord> selectRefundRecordList(RefundRecord refundRecord)
    {
        return refundRecordMapper.selectRefundRecordList(refundRecord);
    }

    /**
     * 根据退款单号查询退款记录
     *
     * @param refundNo 退款单号
     * @return 退款记录
     */
    @Override
    public RefundRecord selectRefundRecordByRefundNo(String refundNo)
    {
        return refundRecordMapper.selectRefundRecordByRefundNo(refundNo);
    }

    /**
     * 新增退款记录
     * 
     * @param refundRecord 退款记录
     * @return 结果
     */
    @Override
    public int insertRefundRecord(RefundRecord refundRecord)
    {
        refundRecord.setCreateTime(DateUtils.getNowDate());
        return refundRecordMapper.insertRefundRecord(refundRecord);
    }

    /**
     * 修改退款记录
     * 
     * @param refundRecord 退款记录
     * @return 结果
     */
    @Override
    public int updateRefundRecord(RefundRecord refundRecord)
    {
        refundRecord.setUpdateTime(DateUtils.getNowDate());
        return refundRecordMapper.updateRefundRecord(refundRecord);
    }

    /**
     * 批量删除退款记录
     * 
     * @param ids 需要删除的退款记录主键
     * @return 结果
     */
    @Override
    public int deleteRefundRecordByIds(Long[] ids)
    {
        return refundRecordMapper.deleteRefundRecordByIds(ids);
    }

    /**
     * 删除退款记录信息
     * 
     * @param id 退款记录主键
     * @return 结果
     */
    @Override
    public int deleteRefundRecordById(Long id)
    {
        return refundRecordMapper.deleteRefundRecordById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int applyRefund(String orderNo, Long userId, String reason) {
        OrderInfo order = lockBuyerOrder(orderNo, userId);
        if (!refundableStatus(order.getStatus())) throw new ServiceException("当前订单状态不能申请退款");
        if (refundRecordMapper.selectLatestForOrder(orderNo, true) != null || order.getRefundTime() != null) {
            throw new ServiceException("这笔订单已有退款申请，请查看售后进度");
        }
        if (Boolean.TRUE.equals(order.getIsBlindBox())) throw new ServiceException("盲盒订单不支持退款");
        validatePayment(order);
        List<OrderDetail> lines = details.selectOrderDetailByOrderNo(orderNo);
        if (lines.isEmpty()) throw new ServiceException("订单没有商品明细");
        if (lines.stream().anyMatch(line -> Long.valueOf(9999L).equals(line.getProductId()))) {
            throw new ServiceException("盲盒订单不支持退款");
        }
        return createRefund(order, reason, userId, orders.selectFulfillmentShopId(orderNo) == null);
    }

    private int createRefund(OrderInfo order, String reason, Long operator, boolean platform) {
        // 平台介入使用数据库 NOW()，售后申请也按整秒记录，避免出现介入早于申请。
        Date now = DateUtils.truncate(DateUtils.getNowDate(), Calendar.SECOND);
        RefundRecord refund = new RefundRecord();
        refund.setRefundNo("R" + UUID.randomUUID().toString().replace("-", ""));
        refund.setOrderNo(order.getOrderNo());
        refund.setUserId(order.getUserId());
        refund.setCreateUser(operator);
        refund.setRefundAmount(order.getPayment());
        refund.setRefundStatus(platform ? OrderStatusConstants.REFUND_PROCESSING : OrderStatusConstants.REFUND_APPLYING);
        refund.setRefundStatusDesc(platform ? "平台处理中" : "待商家审核");
        refund.setPlatformRequestedAt(platform ? now : null);
        refund.setRefundReason(reason);
        refund.setRefundType(2);
        refund.setCreateTime(now);
        refund.setDeleteFlag(0);
        if (refundRecordMapper.insertRefundRecord(refund) != 1) throw new ServiceException("售后申请保存失败");
        return 1;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void requestPlatform(String orderNo, Long userId) {
        lockBuyerOrder(orderNo, userId);
        RefundRecord refund = refundRecordMapper.selectLatestForOrder(orderNo, true);
        if (refund == null || !userId.equals(refund.getUserId())) throw new ServiceException("没有可提交的售后申请");
        transferToPlatform(refund, userId);
    }

    @Override
    @Transactional
    public void openUnassignedRefund(String orderNo, String reason) {
        String explanation = requiredText(reason, 500, "处理原因");
        OrderInfo order = orders.lockOrderForFulfillment(orderNo);
        if (order == null || !OrderStatusConstants.WAIT_SHIP.equals(order.getStatus()) || order.getShipTime() != null
                || order.getRefundTime() != null || orders.selectFulfillmentShopId(orderNo) != null) {
            throw new ServiceException("该订单不属于未发货的归属异常售后");
        }
        validatePayment(order);
        Long operator = SecurityUtils.getUserId();
        RefundRecord refund = refundRecordMapper.selectLatestForOrder(orderNo, true);
        if (refund == null) {
            createRefund(order, explanation, operator, true);
        } else {
            if (!Objects.equals(order.getUserId(), refund.getUserId())) throw new ServiceException("售后归属需要人工核对");
            transferToPlatform(refund, operator);
        }
    }

    private void transferToPlatform(RefundRecord refund, Long operator) {
        if (refund.getPlatformRequestedAt() != null && pending(refund)) return;
        if (refundRecordMapper.requestPlatform(refund.getId(), operator) != 1) {
            throw new ServiceException("此申请当前无法提交平台处理");
        }
    }

    @Override
    @Transactional
    public int provideReturnInstructions(String refundNo, String instructions, Long shopId) {
        String text = requiredText(instructions, 500, "退货地址和说明");
        OrderInfo order = lockReviewOrder(refundNo, shopId);
        RefundRecord refund = activeReview(order, refundNo, shopId);
        if (!requiresReturn(order) || refund.getReturnTrackingNo() != null) {
            throw new ServiceException("当前售后无法修改退货地址和说明");
        }
        return refundRecordMapper.saveReturnInstructions(refund.getId(), text, SecurityUtils.getUserId());
    }

    @Override
    @Transactional
    public int recordReturnShipment(String orderNo, Long userId, String carrier, String trackingNo) {
        String company = requiredText(carrier, 60, "退货物流公司");
        String tracking = trackingNo == null ? "" : trackingNo.trim();
        if (!tracking.matches("[A-Za-z0-9-]{1,80}")) throw new ServiceException("请填写有效的退货物流单号");
        OrderInfo order = lockBuyerOrder(orderNo, userId);
        RefundRecord refund = refundRecordMapper.selectLatestForOrder(orderNo, true);
        if (!pending(refund) || !userId.equals(refund.getUserId()) || !requiresReturn(order)
                || refund.getReturnInstructions() == null) {
            throw new ServiceException("请等待客服提供退货地址后再填写物流");
        }
        return refundRecordMapper.saveReturnShipment(refund.getId(), company, tracking, userId);
    }

    @Override
    public boolean hasPendingRefund(String orderNo) {
        return pending(refundRecordMapper.selectLatestForOrder(orderNo, true));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int processRefund(String refundNo, RefundReview review, Long shopId) {
        Integer status = review.getStatus();
        boolean approve = OrderStatusConstants.REFUND_SUCCESS.equals(status);
        if (!approve && !OrderStatusConstants.REFUND_REJECTED.equals(status)) {
            throw new ServiceException("请选择同意或拒绝退款");
        }
        String opinion = review.getOpinion() == null ? "" : review.getOpinion().trim();
        if (opinion.length() > 500 || ((!approve || shopId == null) && opinion.isEmpty())) {
            throw new ServiceException("请填写 500 字以内的处理说明");
        }
        OrderInfo order = lockReviewOrder(refundNo, shopId);
        RefundRecord refund = activeReview(order, refundNo, shopId);
        List<OrderDetail> lines = Collections.emptyList();
        boolean unassigned = false;
        if (approve) {
            validatePayment(order);
            // Older versions marked the order cancelled at application time.
            boolean legacyCancelled = OrderStatusConstants.CANCELLED.equals(order.getStatus())
                    && order.getCancelTime() == null && order.getRefundAmount() != null;
            if ((!refundableStatus(order.getStatus()) && !legacyCancelled) || order.getRefundTime() != null
                    || refund.getRefundAmount() == null || refund.getRefundAmount().compareTo(order.getPayment()) != 0) {
                throw new ServiceException("订单无法执行全额退款");
            }
            if (requiresReturn(order)) {
                if (!review.isReturned() || refund.getReturnTrackingNo() == null) {
                    throw new ServiceException("请在买家登记退货物流且实物退回后确认退款");
                }
                if (!Objects.equals(refund.getReturnTrackingNo(), review.getReturnTrackingNo())
                        || !Objects.equals(refund.getReturnCarrier(), review.getReturnCarrier())) {
                    throw new ServiceException("退货物流已变化，请刷新后重新核实");
                }
            }
            lines = details.selectOrderDetailByOrderNo(order.getOrderNo());
            unassigned = shopId == null && orders.selectFulfillmentShopId(order.getOrderNo()) == null;
            if (lines.isEmpty() && !unassigned) throw new ServiceException("订单没有商品明细");
        }
        Long operator = SecurityUtils.getUserId();
        Date refundTime = approve ? DateUtils.truncate(DateUtils.getNowDate(), Calendar.SECOND) : null;
        int changed = refundRecordMapper.transitionRefundStatus(refundNo, status,
                OrderStatusConstants.getRefundStatusDesc(status), opinion, refundTime, refund.getRefundStatus(), operator);
        if (changed != 1) throw new ServiceException("售后状态已变化，请刷新后重试");
        if (approve) {
            OrderInfo change = new OrderInfo();
            change.setId(order.getId());
            change.setStatus(OrderStatusConstants.CANCELLED);
            change.setStatusDesc("已退款");
            change.setRefundTime(refundTime);
            change.setRefundAmount(refund.getRefundAmount());
            change.setRefundReason(refund.getRefundReason());
            change.setUpdateTime(refundTime);
            change.setUpdateUser(operator);
            if (orders.updateOrderInfo(change) != 1) throw new ServiceException("订单退款状态保存失败");
            for (OrderDetail line : lines) {
                // An old unassigned order can reference a product row that no longer exists.
                if (!unassigned || productMapper.existsIncludingArchived(line.getProductId())) {
                    productService.restoreProductStock(line.getProductId(), line.getQuantity());
                }
            }
            if (refund.getRefundAmount().signum() > 0
                    && users.creditRefundBalance(order.getUserId(), refund.getRefundAmount()) != 1) {
                throw new ServiceException("退款入账失败，请重试或联系平台");
            }
        }
        return changed;
    }

    private OrderInfo lockReviewOrder(String refundNo, Long shopId) {
        RefundRecord candidate = refundRecordMapper.selectRefundRecordByRefundNo(refundNo);
        if (candidate == null || (shopId == null && candidate.getPlatformRequestedAt() == null)
                || (shopId != null && orders.selectShopOrder(candidate.getOrderNo(), shopId) == null)) {
            throw new AccessDeniedException("售后申请不存在或不在当前处理范围");
        }
        OrderInfo order = orders.lockOrderForFulfillment(candidate.getOrderNo());
        if (order == null) throw new ServiceException("订单状态已变化，请刷新后重试");
        return order;
    }

    private RefundRecord activeReview(OrderInfo order, String refundNo, Long shopId) {
        RefundRecord refund = refundRecordMapper.selectLatestForOrder(order.getOrderNo(), true);
        if (!pending(refund) || !refundNo.equals(refund.getRefundNo())
                || !Objects.equals(order.getUserId(), refund.getUserId())) {
            throw new ServiceException("售后状态已变化，请刷新后重试");
        }
        if ((shopId == null) != (refund.getPlatformRequestedAt() != null)) {
            throw new AccessDeniedException("售后申请已转交其他处理方");
        }
        return refund;
    }

    private static boolean requiresReturn(OrderInfo order) {
        return order.getShipTime() != null || OrderStatusConstants.WAIT_RECEIVE.equals(order.getStatus())
                || OrderStatusConstants.WAIT_REVIEW.equals(order.getStatus()) || OrderStatusConstants.COMPLETED.equals(order.getStatus());
    }

    private static String requiredText(String value, int max, String label) {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty() || text.length() > max) throw new ServiceException("请填写 " + max + " 字以内的" + label);
        return text;
    }

    private OrderInfo lockBuyerOrder(String orderNo, Long userId) {
        OrderInfo order = orders.lockOrderForFulfillment(orderNo);
        if (order == null || Boolean.TRUE.equals(order.getBuyerHidden()) || userId == null || !userId.equals(order.getUserId())) {
            throw new AccessDeniedException("订单不存在或不属于当前账号");
        }
        return order;
    }

    private static void validatePayment(OrderInfo order) {
        if (!OrderStatusConstants.PAYMENT_BALANCE.equals(order.getPaymentType())
                || order.getPayment() == null || order.getPayment().signum() < 0) {
            throw new ServiceException("暂只支持余额支付订单全额退款");
        }
    }

    private static boolean refundableStatus(Integer status) {
        return OrderStatusConstants.WAIT_SHIP.equals(status) || OrderStatusConstants.WAIT_RECEIVE.equals(status)
                || OrderStatusConstants.WAIT_REVIEW.equals(status) || OrderStatusConstants.COMPLETED.equals(status);
    }

    private static boolean pending(RefundRecord refund) {
        return refund != null && (OrderStatusConstants.REFUND_APPLYING.equals(refund.getRefundStatus())
                || OrderStatusConstants.REFUND_PROCESSING.equals(refund.getRefundStatus()));
    }
}
