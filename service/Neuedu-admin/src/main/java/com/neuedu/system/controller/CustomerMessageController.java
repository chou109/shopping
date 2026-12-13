package com.neuedu.system.controller;

import java.util.List;
import java.util.Map;

import com.neuedu.common.utils.SecurityUtils;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import com.neuedu.common.annotation.Log;
import com.neuedu.common.core.controller.BaseController;
import com.neuedu.common.core.domain.AjaxResult;
import com.neuedu.common.enums.BusinessType;
import com.neuedu.system.domain.CustomerMessage;
import com.neuedu.system.service.ICustomerMessageService;
import com.neuedu.web.service.LoginClient;
import org.springframework.security.access.AccessDeniedException;
import com.neuedu.common.core.page.TableDataInfo;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;

/**
 * 客服消息Controller
 * 
 * @author neuedu
 * @date 2025-12-26
 */
@RestController
@RequestMapping("/system/customerMessage")
@Tag(name = "【客服消息】管理")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class CustomerMessageController extends BaseController
{
    private final ICustomerMessageService customerMessageService;

    /**
     * 查询客服消息列表（管理端）
     */
    @Operation(summary = "查询客服消息列表")
    @PreAuthorize("@ss.hasPermi('system:customerMessage:list')")
    @GetMapping("/list")
    public TableDataInfo list(CustomerMessage customerMessage)
    {
        startPage();
        List<CustomerMessage> list = customerMessageService.selectCustomerMessageList(customerMessage);
        return getDataTable(list);
    }

    /**
     * 获取客服消息详细信息
     */
    @Operation(summary = "获取客服消息详细信息")
    @PreAuthorize("@ss.hasPermi('system:customerMessage:query')")
    @GetMapping(value = "/{id}")
    public AjaxResult getInfo(@PathVariable("id") Long id)
    {
        return success(customerMessageService.selectCustomerMessageById(id));
    }

    /**
     * 删除客服消息
     */
    @Operation(summary = "删除客服消息")
    @PreAuthorize("@ss.hasPermi('system:customerMessage:remove')")
    @Log(title = "客服消息", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(customerMessageService.deleteCustomerMessageByIds(ids));
    }

    // ============ 用户端接口 ============

    /**
     * 用户发送消息给平台客服
     */
    @Operation(summary = "用户发送消息给平台客服")
    @PostMapping("/user/send")
    public AjaxResult userSendMessage(@RequestBody Map<String, Object> params)
    {
        Long userId = getUserId();
        String userName = getUsername();
        String content = params.get("content") instanceof String ? ((String) params.get("content")).trim() : "";
        if (content.isEmpty() || content.length() > 500) return error("请输入 500 字以内的消息");
        Object receiver = params.get("receiverId");
        if (receiver != null && !CustomerMessage.PLATFORM_SUPPORT_ID.toString().equals(receiver.toString())) {
            return error("请在平台客服会话发送新消息");
        }
        if (Boolean.TRUE.equals(params.get("handoff"))) {
            return success(customerMessageService.sendHandoff(userId, userName, content));
        }
        if (params.get("orderNo") instanceof String && !((String) params.get("orderNo")).trim().isEmpty()) {
            return success(customerMessageService.sendPlatformOrderMessage(userId, userName, content,
                    (String) params.get("orderNo")));
        }
        CustomerMessage message = customerMessageService.sendMessageToAdmin(
            userId, userName, null, content, CustomerMessage.MESSAGE_TYPE_TEXT, CustomerMessage.PLATFORM_SUPPORT_ID);
        return success(message);
    }

    /**
     * 获取用户的消息列表
     */
    @Operation(summary = "获取用户的消息列表")
    @GetMapping("/user/messages")
    public AjaxResult getUserMessages(@RequestParam(required = false) Long receiverId)
    {
        Long userId = getUserId();
        List<CustomerMessage> messages = customerMessageService.getUserMessages(userId, receiverId);
        Map<String, Object> handoff = customerMessageService.getUserHandoff(userId, receiverId);
        return success(messages).put("handoff", handoff);
    }

    /**
     * 获取用户未读消息数量
     */
    @Operation(summary = "获取用户未读消息数量")
    @GetMapping("/user/unread/count")
    public AjaxResult getUserUnreadCount()
    {
        Long userId = getUserId();
        Long count = customerMessageService.countUnreadByUserId(userId);
        return success(count);
    }

    /**
     * 用户标记消息为已读
     */
    @Operation(summary = "用户标记消息为已读")
    @PutMapping("/user/read")
    public AjaxResult userMarkAsRead(@RequestParam(required = false) Long receiverId,
                                     @RequestParam(required = false) Long throughId)
    {
        Long userId = getUserId();
        String sessionId;
        if (receiverId != null && receiverId > 0) {
            sessionId = "CS_" + userId + "_TO_" + receiverId;
        } else {
            sessionId = customerMessageService.generateSessionId(userId);
        }
        int result = customerMessageService.markAsRead(sessionId, CustomerMessage.SENDER_TYPE_USER, throughId);
        return success(result);
    }

    /**
     * 获取用户的会话列表
     */
    @Operation(summary = "获取用户的会话列表")
    @GetMapping("/user/sessions")
    public AjaxResult getUserSessions()
    {
        Long userId = getUserId();
        List<Map<String, Object>> sessions = customerMessageService.getUserSessionList(userId);
        return success(sessions);
    }

    @GetMapping("/user/shops/{shopId}")
    public AjaxResult getShopConversation(@PathVariable Long shopId) {
        return success(customerMessageService.getBuyerShopConversation(getUserId(), shopId));
    }

    @PostMapping("/user/shops/{shopId}")
    public AjaxResult sendShopMessage(@PathVariable Long shopId, @RequestBody ShopMessageDraft draft) {
        return success(customerMessageService.sendBuyerShopMessage(getUserId(), getUsername(), shopId,
                draft.getContent(), draft.getOrderNo(), draft.getProductId()));
    }

    @PutMapping("/user/shops/{shopId}/read")
    public AjaxResult markShopConversationRead(@PathVariable Long shopId, @RequestParam(required = false) Long throughId) {
        return success(customerMessageService.markBuyerShopConversationRead(getUserId(), shopId, throughId));
    }

    // ============ 平台客服接口 ============

    /**
     * 平台回复消息给用户
     */
    @Operation(summary = "平台客服回复消息给用户")
    @PostMapping("/admin/reply")
    public AjaxResult adminReplyMessage(@RequestBody Map<String, Object> params)
    {
        requirePlatformSupport();
        Long userId = getUserId();
        String sessionId = params.get("sessionId") instanceof String ? (String) params.get("sessionId") : "";
        String content = params.get("content") instanceof String ? ((String) params.get("content")).trim() : "";
        
        if (sessionId.trim().isEmpty() || sessionId.length() > 64) {
            return error("会话ID不能为空");
        }
        if (content.isEmpty() || content.length() > 500) {
            return error("请输入 500 字以内的消息");
        }
        if (!customerMessageService.isAdminSessionOwned(sessionId, null)) {
            return AjaxResult.error(403, "无权回复此客服会话");
        }

        String adminName = getUsername();
        
        CustomerMessage message = customerMessageService.sendMessageToUser(
            sessionId, userId, adminName, content, CustomerMessage.MESSAGE_TYPE_TEXT, messageId(params.get("requestId")));
        return success(message);
    }

    /**
     * 获取平台客服的会话列表（含历史店铺会话）
     */
    @Operation(summary = "获取平台客服的会话列表")
    @GetMapping("/admin/sessions")
    public AjaxResult getAdminSessions()
    {
        requirePlatformSupport();
        List<Map<String, Object>> sessions = customerMessageService.getAdminSessionList(null);
        return success(sessions);
    }

    @PutMapping("/admin/session/{sessionId}/handoff/{requestId}")
    @Log(title = "人工客服受理", businessType = BusinessType.UPDATE, isSaveRequestData = false, isSaveResponseData = false)
    public AjaxResult updateHandoff(@PathVariable String sessionId, @PathVariable Long requestId,
                                    @RequestBody Map<String, String> body)
    {
        requirePlatformSupport();
        boolean changed = customerMessageService.transitionHandoff(sessionId, requestId, body.get("state"),
                getUserId(), null, body.get("resolution"), messageId(body.get("throughId")));
        return changed ? success() : AjaxResult.error(409, "受理状态已更新或请求已失效，请刷新后重试");
    }

    /**
     * 获取指定会话的消息列表
     */
    @Operation(summary = "获取指定会话的消息列表")
    @GetMapping("/admin/session/{sessionId}")
    public AjaxResult getSessionMessages(@PathVariable String sessionId)
    {
        requirePlatformSupport();
        if (!customerMessageService.isAdminSessionOwned(sessionId, null)) {
            return AjaxResult.error(403, "无权访问此客服会话");
        }
        List<CustomerMessage> messages = customerMessageService.getAdminSessionMessages(sessionId, null);
        return success(messages);
    }

    /**
     * 获取平台客服未读消息数量
     */
    @Operation(summary = "获取平台客服未读消息数量")
    @GetMapping("/admin/unread/count")
    public AjaxResult getAdminUnreadCount()
    {
        requirePlatformSupport();
        Long count = customerMessageService.countUnreadByAdmin(null);
        return success(count);
    }

    /**
     * 平台标记会话消息为已读
     */
    @Operation(summary = "平台客服标记会话消息为已读")
    @PutMapping("/admin/read/{sessionId}")
    public AjaxResult adminMarkAsRead(@PathVariable String sessionId, @RequestParam(required = false) Long throughId)
    {
        requirePlatformSupport();
        if (!customerMessageService.isAdminSessionOwned(sessionId, null)) {
            return AjaxResult.error(403, "无权操作此客服会话");
        }
        int result = customerMessageService.markAdminSessionAsRead(sessionId, null, throughId);
        return success(result);
    }

    private Long messageId(Object value) {
        if (value == null) return null;
        try {
            return Long.valueOf(value.toString());
        } catch (NumberFormatException e) {
            throw new com.neuedu.common.exception.ServiceException("消息编号无效");
        }
    }

    private void requirePlatformSupport() {
        if (!LoginClient.PLATFORM.getKey().equals(SecurityUtils.getLoginUser().getClientType())) {
            throw new AccessDeniedException("仅平台客服可以处理该会话");
        }
    }

    @Data
    public static class ShopMessageDraft {
        private String content;
        private String orderNo;
        private Long productId;
    }
}
