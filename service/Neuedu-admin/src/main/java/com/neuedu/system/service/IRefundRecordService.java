package com.neuedu.system.service;

import java.util.List;
import com.neuedu.system.domain.RefundRecord;
import com.neuedu.system.domain.RefundReview;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * 退款记录Service接口
 * 
 * @author ruoyi
 * @date 2025-12-16
 */
public interface IRefundRecordService extends IService<RefundRecord>
{
    /**
     * 查询退款记录
     * 
     * @param id 退款记录主键
     * @return 退款记录
     */
    public RefundRecord selectRefundRecordById(Long id);

    /**
     * 查询退款记录列表
     *
     * @param refundRecord 退款记录
     * @return 退款记录集合
     */
    public List<RefundRecord> selectRefundRecordList(RefundRecord refundRecord);

    /**
     * 根据退款单号查询退款记录
     *
     * @param refundNo 退款单号
     * @return 退款记录
     */
    RefundRecord selectRefundRecordByRefundNo(String refundNo);


    /**
     * 新增退款记录
     * 
     * @param refundRecord 退款记录
     * @return 结果
     */
    public int insertRefundRecord(RefundRecord refundRecord);

    /**
     * 申请退款
     *
     * @param orderNo 订单编号
     * @param userId 用户ID
     * @param reason 退款原因
     * @return 结果
     */
    int applyRefund(String orderNo, Long userId, String reason);


    /**
     * 处理退款
     *
     * @param refundNo 退款单号
     * @param review 审核结果与核验的退货物流
     * @param shopId 本店范围，平台审核使用 null
     * @return 结果
     */
    int processRefund(String refundNo, RefundReview review, Long shopId);

    void requestPlatform(String orderNo, Long userId);

    void openUnassignedRefund(String orderNo, String reason);

    int provideReturnInstructions(String refundNo, String instructions, Long shopId);

    int recordReturnShipment(String orderNo, Long userId, String carrier, String trackingNo);

    boolean hasPendingRefund(String orderNo);

    /**
     * 修改退款记录
     * 
     * @param refundRecord 退款记录
     * @return 结果
     */
    public int updateRefundRecord(RefundRecord refundRecord);

    /**
     * 批量删除退款记录
     * 
     * @param ids 需要删除的退款记录主键集合
     * @return 结果
     */
    public int deleteRefundRecordByIds(Long[] ids);

    /**
     * 删除退款记录信息
     * 
     * @param id 退款记录主键
     * @return 结果
     */
    public int deleteRefundRecordById(Long id);


}
