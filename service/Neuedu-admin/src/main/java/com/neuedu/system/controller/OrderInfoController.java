package com.neuedu.system.controller;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.security.SecureRandom;
import java.util.ArrayList;

import com.neuedu.common.utils.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import com.neuedu.common.annotation.Log;
import com.neuedu.common.core.controller.BaseController;
import com.neuedu.common.core.domain.AjaxResult;
import com.neuedu.common.enums.BusinessType;
import com.neuedu.system.domain.OrderInfo;
import com.neuedu.system.domain.Product;
import com.neuedu.system.service.IOrderInfoService;
import com.neuedu.system.service.IProductService;
import com.neuedu.system.service.IRefundRecordService;
import com.neuedu.system.service.BlindBoxLockRegistry;
import com.neuedu.system.service.BlindBoxPrizePolicy;
import com.neuedu.system.mapper.SysUserMapper;
import com.neuedu.system.mapper.OrderInfoMapper;
import com.neuedu.system.constants.OrderStatusConstants;
import com.neuedu.system.util.OrderStatusUtil;
import com.neuedu.common.core.page.TableDataInfo;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;

/**
 * 订单Controller
 * 
 * @author ruoyi
 * @date 2025-12-13
 */
@RestController
@RequestMapping("/system/orderInfo")
@Tag(name = "【订单】管理")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class OrderInfoController extends BaseController {
    private static final BigDecimal BLIND_BOX_PRICE = new BigDecimal("500");
    private static final Long BLIND_BOX_PRODUCT_ID = 9999L;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final BlindBoxLockRegistry BLIND_BOX_LOCKS = new BlindBoxLockRegistry(512);

    private final IOrderInfoService orderInfoService;

    @Autowired
    private SysUserMapper sysUserMapper;

    @Autowired
    private IProductService productService;

    @Autowired
    private OrderInfoMapper orders;

    @Autowired
    private IRefundRecordService refundService;

    /**
     * 查询我的订单列表（用户端）
     */
    @Operation(summary = "查询我的订单列表")
    @GetMapping
    public TableDataInfo myOrders(@RequestParam(required = false) Integer status) {
        Long userId = SecurityUtils.getUserId();
        if (userId == null) {
            return getDataTable(null);
        }

        startPage();
        List<OrderInfo> list = orderInfoService.selectOrderListByUserId(userId, status);
        return getDataTable(list);
    }

    /**
     * 获取我的订单数量
     */
    @Operation(summary = "获取我的订单数量")
    @GetMapping("/my/count")
    public AjaxResult myOrderCount() {
        Long userId = SecurityUtils.getUserId();
        if (userId == null) {
            return success(0);
        }
        List<OrderInfo> list = orderInfoService.selectOrderListByUserId(userId, null);
        return success(list != null ? list.size() : 0);
    }

    /**
     * 检查用户是否可以购买盲盒
     */
    @Operation(summary = "检查盲盒购买资格")
    @GetMapping("/blind-box/check")
    public AjaxResult checkBlindBoxPurchase() {
        Long userId = SecurityUtils.getUserId();
        if (userId == null) {
            return error("用户未登录");
        }
        
        if (orders.hasBlindBoxOrder(userId)) {
            return error("每个用户只能购买一次盲盒，您已经购买过了");
        }
        return success("可以购买");
    }

    /** 服务端抽取奖品并创建固定金额盲盒订单。客户端只能提交收货地址。 */
    @Operation(summary = "抽取盲盒并创建订单")
    @Log(title = "盲盒订单", businessType = BusinessType.INSERT)
    @PostMapping("/blind-box/create")
    @Transactional(rollbackFor = Exception.class)
    public AjaxResult createBlindBoxOrder(@RequestParam Long addressId) {
        Long userId = SecurityUtils.getUserId();
        if (userId == null) {
            return error("用户未登录");
        }
        Object userLock = BLIND_BOX_LOCKS.lockFor(userId);
        synchronized (userLock) {
            try {
                // Serialize this user's eligibility check and order insert across service instances.
                if (sysUserMapper.lockUserForUpdate(userId) == null) {
                    return error("用户不存在或已停用");
                }
                if (orders.hasBlindBoxOrder(userId)) {
                    return error("每个用户只能购买一次盲盒，您已经购买过了");
                }
                Product prize = selectBlindBoxPrize();
                if (prize == null) {
                    return error("暂无可抽取的奖品，请稍后重试");
                }
                OrderInfo order = orderInfoService.createDirectOrderWithOptions(
                    userId, prize.getId(), 1, addressId, BLIND_BOX_PRICE, "【盲盒】");
                return success(order);
            } catch (RuntimeException e) {
                return error(e.getMessage());
            }
        }
    }

    private Product selectBlindBoxPrize() {
        int roll = RANDOM.nextInt(100);
        Long preferredShop = BlindBoxPrizePolicy.preferredShop(roll, RANDOM.nextInt(7));
        List<Long> shopChoices = new ArrayList<>();
        shopChoices.add(preferredShop);
        if (!shopChoices.contains(10L)) shopChoices.add(10L);
        if (!shopChoices.contains(11L)) shopChoices.add(11L);
        for (Long shopId : shopChoices) {
            Product query = eligiblePrizeQuery(shopId);
            Product prize = pickPrize(productService.selectProductList(query));
            if (prize != null) return prize;
        }
        return pickPrize(productService.selectProductList(eligiblePrizeQuery(null)));
    }

    private Product eligiblePrizeQuery(Long shopId) {
        Product query = new Product();
        query.setStatus(1);
        query.setMinStock(1L);
        query.setIsBlindBox(0);
        query.setShopId(shopId);
        return query;
    }

    private Product pickPrize(List<Product> products) {
        if (products == null) return null;
        List<Product> eligible = new ArrayList<>();
        for (Product product : products) {
            if (product != null && product.getId() != null && !BLIND_BOX_PRODUCT_ID.equals(product.getId())
                && Integer.valueOf(1).equals(product.getStatus())
                && (product.getStock() == null || product.getStock() > 0)
                && !Integer.valueOf(1).equals(product.getIsBlindBox())) {
                eligible.add(product);
            }
        }
        return eligible.isEmpty() ? null : eligible.get(RANDOM.nextInt(eligible.size()));
    }

    /**
     * 创建订单（从购物车，用户端）
     */
    @Operation(summary = "创建订单（从购物车）")
    @Log(title = "订单", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult createOrder(@RequestParam Long addressId,
                                  @RequestParam(required = false) List<Long> cartIds,
                                  @RequestParam(required = false) BigDecimal expectedPayment,
                                  @RequestParam(required = false) String requestId) {
        Long userId = SecurityUtils.getUserId();
        if (userId == null) {
            return error("用户未登录");
        }

        try {
            OrderInfo orderInfo = orderInfoService.createOrderFromCart(userId, addressId, cartIds, expectedPayment, requestId);
            return success(orderInfo);
        } catch (RuntimeException e) {
            return error(e.getMessage());
        }
    }

    /**
     * 直接购买创建订单（单个商品，用户端）
     * 普通商品直接购买；盲盒订单必须使用服务端抽奖接口。
     */
    @Operation(summary = "直接购买创建订单")
    @Log(title = "订单", businessType = BusinessType.INSERT)
    @PostMapping("/direct")
    public AjaxResult createDirectOrder(@RequestBody Map<String, Object> params) {
        Long userId = SecurityUtils.getUserId();
        if (userId == null) {
            return error("用户未登录");
        }
        if (params == null) {
            return error("订单参数不能为空");
        }

        try {
            Long productId = positiveLong(params.get("productId"), "商品 ID");
            Integer quantity = positiveInteger(params.get("quantity"), "购买数量");
            Long addressId = positiveLong(params.get("addressId"), "收货地址 ID");
            Object blindBoxParam = params.get("isBlindBox");
            if (blindBoxParam != null && !("true".equalsIgnoreCase(blindBoxParam.toString())
                    || "false".equalsIgnoreCase(blindBoxParam.toString()))) {
                return error("盲盒参数格式无效");
            }
            boolean requestedBlindBox = blindBoxParam != null && Boolean.parseBoolean(blindBoxParam.toString());
            if (BLIND_BOX_PRODUCT_ID.equals(productId) || requestedBlindBox) {
                return error("盲盒请通过盲盒页面购买");
            }
            Product product = productService.selectProductById(productId);
            if (product == null || Integer.valueOf(1).equals(product.getIsBlindBox())) {
                return error("该商品不能通过普通购买接口下单");
            }
            BigDecimal expected = null;
            if (params.get("expectedPayment") != null) {
                try {
                    expected = new BigDecimal(params.get("expectedPayment").toString());
                } catch (NumberFormatException e) {
                    return error("订单金额格式无效");
                }
            }
            String requestId = params.get("requestId") == null ? null : params.get("requestId").toString();
            OrderInfo orderInfo = orderInfoService.createDirectOrder(userId, productId, quantity, addressId, expected, requestId);
            return success(orderInfo);
        } catch (RuntimeException e) {
            return error(e.getMessage());
        }
    }

    private Long positiveLong(Object value, String fieldName) {
        try {
            long parsed = Long.parseLong(value.toString());
            if (parsed > 0) {
                return parsed;
            }
        } catch (RuntimeException ignored) {
            // Return a consistent client-facing validation error for missing or malformed values.
        }
        throw new IllegalArgumentException(fieldName + "必须为正整数");
    }

    private Integer positiveInteger(Object value, String fieldName) {
        try {
            int parsed = Integer.parseInt(value.toString());
            if (parsed > 0) {
                return parsed;
            }
        } catch (RuntimeException ignored) {
            // Return a consistent client-facing validation error for missing or malformed values.
        }
        throw new IllegalArgumentException(fieldName + "必须为正整数");
    }

    /**
     * 获取订单详情（用户端）
     */
    @Operation(summary = "获取订单详情")
    @GetMapping("/detail/{orderNo}")
    public AjaxResult getOrderDetail(@PathVariable String orderNo) {
        Long userId = SecurityUtils.getUserId();
        OrderInfo orderInfo = orderInfoService.selectOrderInfoByOrderNo(orderNo);

        if (orderInfo == null || Boolean.TRUE.equals(orderInfo.getBuyerHidden())) {
            return error("订单不存在");
        }

        // 验证订单是否属于当前用户
        if (!orderInfo.getUserId().equals(userId)) {
            return error("无权查看此订单");
        }

        return success(orderInfo);
    }

    /**
     * 取消订单（用户端）
     */
    @Operation(summary = "取消订单")
    @Log(title = "订单", businessType = BusinessType.UPDATE)
    @PutMapping("/{orderNo}/cancel")
    public AjaxResult cancelOrder(@PathVariable String orderNo, @RequestParam String cancelReason) {
        Long userId = SecurityUtils.getUserId();
        OrderInfo orderInfo = orderInfoService.selectOrderInfoByOrderNo(orderNo);

        if (orderInfo == null) {
            return error("订单不存在");
        }

        // 验证订单是否属于当前用户
        if (!orderInfo.getUserId().equals(userId)) {
            return error("无权操作此订单");
        }

        try {
            int result = orderInfoService.cancelOrder(orderNo, cancelReason);
            return toAjax(result);
        } catch (RuntimeException e) {
            return error(e.getMessage());
        }
    }

    /**
     * 支付订单（用户端）
     */
    @Operation(summary = "支付订单")
    @Log(title = "订单", businessType = BusinessType.UPDATE)
    @PutMapping("/{orderNo}/pay")
    public AjaxResult payOrder(@PathVariable String orderNo, @RequestParam Integer paymentType) {
        Long userId = SecurityUtils.getUserId();
        OrderInfo orderInfo = orderInfoService.selectOrderInfoByOrderNo(orderNo);

        if (orderInfo == null) {
            return error("订单不存在");
        }

        // 验证订单是否属于当前用户
        if (!orderInfo.getUserId().equals(userId)) {
            return error("无权操作此订单");
        }

        try {
            int result = orderInfoService.payOrder(orderNo, paymentType);
            if (result == IOrderInfoService.PAYMENT_EXPIRED) return error("订单已超时，库存已释放，请重新下单");
            return toAjax(result);
        } catch (RuntimeException e) {
            return error(e.getMessage());
        }
    }

    /**
     * 确认收货（用户端）
     */
    @Operation(summary = "确认收货")
    @Log(title = "订单", businessType = BusinessType.UPDATE)
    @PutMapping("/{orderNo}/confirm-receipt")
    public AjaxResult confirmReceipt(@PathVariable String orderNo) {
        Long userId = SecurityUtils.getUserId();
        OrderInfo orderInfo = orderInfoService.selectOrderInfoByOrderNo(orderNo);

        if (orderInfo == null) {
            return error("订单不存在");
        }

        // 验证订单是否属于当前用户
        if (!orderInfo.getUserId().equals(userId)) {
            return error("无权操作此订单");
        }

        try {
            int result = orderInfoService.confirmReceipt(orderNo);
            return toAjax(result);
        } catch (RuntimeException e) {
            return error(e.getMessage());
        }
    }

    /**
     * 完成订单（评价后，用户端）
     */
    @Operation(summary = "完成订单")
    @Log(title = "订单", businessType = BusinessType.UPDATE)
    @PutMapping("/{orderNo}/complete")
    public AjaxResult completeOrder(@PathVariable String orderNo) {
        Long userId = SecurityUtils.getUserId();
        OrderInfo orderInfo = orderInfoService.selectOrderInfoByOrderNo(orderNo);

        if (orderInfo == null) {
            return error("订单不存在");
        }

        // 验证订单是否属于当前用户
        if (!orderInfo.getUserId().equals(userId)) {
            return error("无权操作此订单");
        }

        try {
            int result = orderInfoService.completeOrder(orderNo);
            return toAjax(result);
        } catch (RuntimeException e) {
            return error(e.getMessage());
        }
    }

    /**
     * 申请退款（用户端）
     */
    @Operation(summary = "申请退款")
    @Log(title = "订单", businessType = BusinessType.UPDATE)
    @PostMapping("/apply-refund")
    public AjaxResult applyRefund(@RequestBody Map<String, Object> refundData) {
        return applyRefundForUser(SecurityUtils.getUserId(), refundData);
    }

    AjaxResult applyRefundForUser(Long userId, Map<String, Object> refundData) {
        if (userId == null) {
            return error("用户未登录");
        }
        if (refundData == null || !(refundData.get("orderNo") instanceof String)
                || ((String) refundData.get("orderNo")).trim().isEmpty()) {
            return error("订单编号不能为空");
        }
        String orderNo = ((String) refundData.get("orderNo")).trim();
        Object reason = refundData.get("reason");
        Object description = refundData.get("description");
        if (!(reason instanceof String) || ((String) reason).trim().isEmpty()) {
            return error("请选择退款原因");
        }
        if (description != null && !(description instanceof String)) {
            return error("退款说明格式不正确");
        }
        String text = ((String) reason).trim();
        if (description != null && !((String) description).trim().isEmpty()) {
            text += "：" + ((String) description).trim();
        }
        if (text.length() > 500) return error("退款原因和说明合计不能超过500个字符");
        return toAjax(refundService.applyRefund(orderNo, userId, text));
    }

    @PutMapping("/{orderNo}/refund/platform")
    @Log(title = "申请平台售后", businessType = BusinessType.UPDATE)
    public AjaxResult requestPlatform(@PathVariable String orderNo) {
        refundService.requestPlatform(orderNo, SecurityUtils.getUserId());
        return success();
    }

    @PutMapping("/{orderNo}/refund/return-shipment")
    @Log(title = "消费者登记退货物流", businessType = BusinessType.UPDATE, isSaveRequestData = false, isSaveResponseData = false)
    public AjaxResult recordReturnShipment(@PathVariable String orderNo, @RequestBody Map<String, String> body) {
        return toAjax(refundService.recordReturnShipment(orderNo, SecurityUtils.getUserId(),
                body.get("carrier"), body.get("trackingNo")));
    }

    /**
     * 获取订单统计（用户端）
     */
    @Operation(summary = "获取我的订单统计")
    @GetMapping("/statistics")
    public AjaxResult getMyOrderStatistics() {
        Long userId = SecurityUtils.getUserId();
        if (userId == null) {
            return error("用户未登录");
        }

        Map<String, Object> statistics = orderInfoService.getUserOrderStatistics(userId);
        return success(statistics);
    }

    /**
     * 用户删除自己的订单
     */
    @Operation(summary = "用户删除订单")
    @Log(title = "订单", businessType = BusinessType.DELETE)
    @PostMapping("/delete-my-order")
    public AjaxResult userDelete(@RequestParam("id") Long id) {
        Long userId = SecurityUtils.getUserId();
        if (userId == null) {
            return AjaxResult.error("用户未登录");
        }
        // 验证订单属于当前用户
        OrderInfo order = orderInfoService.selectOrderInfoById(id);
        if (order == null) {
            return AjaxResult.error("订单不存在");
        }
        if (!order.getUserId().equals(userId)) {
            return AjaxResult.error("无权删除此订单");
        }
        if (!OrderStatusUtil.canDelete(order.getStatus())) {
            return AjaxResult.error("仅待付款、已完成或已取消的订单可以删除");
        }
        if (orderInfoService.deleteMyOrderForUser(id, userId) == 0) {
            return AjaxResult.error("订单状态已变更或订单已删除，请刷新后重试");
        }
        return success("订单已删除");
    }

}
