package com.neuedu.system.service.impl;

import java.util.Date;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import com.neuedu.common.exception.ServiceException;
import com.neuedu.common.utils.DateUtils;
import com.neuedu.common.utils.SecurityUtils;
import com.neuedu.system.domain.OrderInfo;
import com.neuedu.system.domain.Product;
import com.neuedu.system.domain.Shop;
import com.neuedu.system.mapper.OrderInfoMapper;
import com.neuedu.system.mapper.ProductMapper;
import com.neuedu.system.mapper.ShopMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.BadSqlGrammarException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.neuedu.system.mapper.CustomerMessageMapper;
import com.neuedu.system.domain.CustomerMessage;
import com.neuedu.system.service.ICustomerMessageService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;

/**
 * 客服消息Service业务层处理
 * 
 * @author neuedu
 * @date 2025-12-26
 */
@Service
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class CustomerMessageServiceImpl extends ServiceImpl<CustomerMessageMapper, CustomerMessage> implements ICustomerMessageService
{
    private static final Long PLATFORM_SUPPORT_ID = CustomerMessage.PLATFORM_SUPPORT_ID;
    private final CustomerMessageMapper customerMessageMapper;
    private final ShopMapper shops;
    private final OrderInfoMapper orders;
    private final ProductMapper products;
    private final MerchantShopAccess shopAccess;

    @Override
    @Transactional
    public CustomerMessage sendHandoff(Long userId, String userName, String content) {
        return startConsultation(newBuyerMessage(userId, userName, null, requireText(content),
                CustomerMessage.MESSAGE_TYPE_TEXT, PLATFORM_SUPPORT_ID), "gogo");
    }

    private CustomerMessage startConsultation(CustomerMessage message, String source) {
        customerMessageMapper.insertCustomerMessage(message);
        try {
            customerMessageMapper.openHandoff(message.getSessionId(), message.getId(), source);
        } catch (BadSqlGrammarException ex) {
            if (!missingHandoffTable(ex)) throw ex;
            throw new ServiceException("平台人工受理暂未启用，请稍后重试");
        }
        return message;
    }

    @Override
    @Transactional
    public CustomerMessage sendPlatformOrderMessage(Long userId, String userName, String content, String orderNo) {
        OrderInfo order = requireBuyerOrder(userId, orderNo);
        CustomerMessage message = newBuyerMessage(userId, userName, null, requireText(content),
                CustomerMessage.MESSAGE_TYPE_TEXT, PLATFORM_SUPPORT_ID);
        attachOrder(message, order);
        return startConsultation(message, "order");
    }

    @Override
    public Map<String, Object> getBuyerShopConversation(Long userId, Long shopId) {
        Shop shop = shops.selectShopById(shopId);
        String shopName = shop == null || shop.getShopName() == null ? "" : shop.getShopName();
        List<CustomerMessage> messages = customerMessageMapper.selectShopMessages(shopId, shopSessionId(userId, shopId));
        CustomerMessage last = messages.isEmpty() ? null : messages.get(messages.size() - 1);
        String state = last == null ? "" : CustomerMessage.SENDER_TYPE_USER.equals(last.getSenderType())
                ? "pending" : last.getShopResolvedAt() == null ? "replied" : "resolved";
        return Map.of(
                "shopName", shopName,
                "shopState", state,
                "available", shop != null && shops.hasShopSupport(shopId),
                "messages", messages);
    }

    @Override
    @Transactional
    public CustomerMessage sendBuyerShopMessage(Long userId, String userName, Long shopId, String content,
                                                String orderNo, Long productId) {
        String text = requireText(content);
        if (shops.lockShopById(shopId) == null || !shops.hasShopSupport(shopId)) {
            throw new ServiceException("该店铺客服暂不可用，请联系平台客服");
        }
        CustomerMessage message = newBuyerMessage(userId, userName, null, text,
                CustomerMessage.MESSAGE_TYPE_TEXT, null);
        message.setSessionId(shopSessionId(userId, shopId));
        message.setShopId(shopId);
        if (orderNo != null && !orderNo.trim().isEmpty()) {
            OrderInfo order = requireBuyerOrder(userId, orderNo);
            if (!shopId.equals(order.getShopId())) {
                throw new ServiceException("该订单无法交给此店铺处理，请联系平台客服");
            }
            attachOrder(message, order);
        }
        if (productId != null) {
            Product product = products.selectPublicProductOffer(productId);
            if (product == null || !shopId.equals(product.getShopId())) {
                throw new ServiceException("该商品不属于此店铺或已不可用");
            }
            message.setProductId(productId);
        }
        customerMessageMapper.insertCustomerMessage(message);
        return message;
    }

    @Override
    public int markBuyerShopConversationRead(Long userId, Long shopId, Long throughId) {
        return customerMessageMapper.markShopSessionRead(shopId, shopSessionId(userId, shopId),
                CustomerMessage.SENDER_TYPE_USER, throughId);
    }

    @Override
    public List<Map<String, Object>> getMerchantSupportSessions() {
        return customerMessageMapper.selectShopSessionList(shopAccess.requireShop().getId());
    }

    @Override
    public List<CustomerMessage> getMerchantSupportMessages(String sessionId) {
        Long shopId = shopAccess.requireShop().getId();
        List<CustomerMessage> messages = customerMessageMapper.selectShopMessages(shopId, sessionId);
        if (messages.isEmpty()) throw new AccessDeniedException("无权访问此店铺会话");
        return messages;
    }

    @Override
    @Transactional
    public CustomerMessage replyToShopConversation(String sessionId, String content) {
        String text = requireText(content);
        Shop shop = shopAccess.lockShop();
        Long buyerId = requireShopSessionBuyer(shop.getId(), sessionId);
        CustomerMessage message = newReply(sessionId, buyerId, SecurityUtils.getUserId(),
                "店铺客服", text, CustomerMessage.MESSAGE_TYPE_TEXT);
        message.setShopId(shop.getId());
        customerMessageMapper.insertCustomerMessage(message);
        return message;
    }

    @Override
    @Transactional
    public int markMerchantSupportRead(String sessionId, Long throughId) {
        Long shopId = shopAccess.lockShop().getId();
        requireShopSessionBuyer(shopId, sessionId);
        return customerMessageMapper.markShopSessionRead(shopId, sessionId, CustomerMessage.SENDER_TYPE_ADMIN, throughId);
    }

    @Override
    @Transactional
    public void resolveShopConversation(String sessionId, Long messageId) {
        Long shopId = shopAccess.lockShop().getId();
        requireShopSessionBuyer(shopId, sessionId);
        if (messageId == null || customerMessageMapper.resolveShopSession(shopId, sessionId, messageId) != 1) {
            throw new ServiceException("请核对最新消息，回复后再标记为已解决");
        }
    }

    private Long requireShopSessionBuyer(Long shopId, String sessionId) {
        Long buyerId = customerMessageMapper.selectShopSessionBuyer(shopId, sessionId);
        if (buyerId == null) throw new AccessDeniedException("无权访问此店铺会话");
        return buyerId;
    }

    private String shopSessionId(Long buyerId, Long shopId) {
        return "CS_" + buyerId + "_SHOP_" + shopId;
    }

    private OrderInfo requireBuyerOrder(Long userId, String orderNo) {
        String number = orderNo.trim();
        if (number.isEmpty() || number.length() > 60) throw new ServiceException("订单编号无效");
        OrderInfo order = orders.selectOrderInfoByOrderNo(number);
        if (order == null || !userId.equals(order.getUserId()) || Boolean.TRUE.equals(order.getBuyerHidden())) {
            throw new ServiceException("该订单不属于当前账号或已不可用");
        }
        return order;
    }

    private void attachOrder(CustomerMessage message, OrderInfo order) {
        message.setOrderId(order.getId());
        message.setOrderNo(order.getOrderNo());
    }

    private String requireText(String content) {
        String text = content == null ? "" : content.trim();
        if (text.isEmpty() || text.length() > 500) throw new ServiceException("请输入 500 字以内的消息");
        return text;
    }

    @Override
    public Map<String, Object> getUserHandoff(Long userId, Long receiverId) {
        if (!PLATFORM_SUPPORT_ID.equals(receiverId)) return null;
        String sessionId = generateSessionId(userId) + "_TO_" + PLATFORM_SUPPORT_ID;
        return buyerHandoff(selectHandoffs(Collections.singletonList(sessionId)).get(sessionId));
    }

    private Map<String, Object> buyerHandoff(Map<String, Object> handoff) {
        if (handoff != null) {
            handoff.remove("acceptedBy");
            handoff.remove("resolvedBy");
        }
        return handoff;
    }

    @Override
    @Transactional
    public boolean transitionHandoff(String sessionId, Long requestId, String state, Long actorId, Long receiverScope,
                                     String resolution, Long throughId) {
        if (!isAdminSessionOwned(sessionId, receiverScope)) {
            throw new AccessDeniedException("无权操作此客服会话");
        }
        if (!"in_progress".equals(state) && !"resolved".equals(state)) {
            throw new ServiceException("无效的受理状态");
        }
        boolean resolving = "resolved".equals(state);
        String result = resolving ? requireText(resolution) : null;
        if (resolving && throughId == null) throw new ServiceException("请核对最新消息后再办结");
        try {
            int changed = customerMessageMapper.transitionHandoff(sessionId, requestId, state, actorId, result, throughId);
            if (changed == 1 && resolving) {
                CustomerMessage receipt = newReply(sessionId, extractUserIdFromSession(sessionId), actorId,
                        "平台客服", "处理结果 · " + result, CustomerMessage.MESSAGE_TYPE_TEXT);
                customerMessageMapper.insertCustomerMessage(receipt);
            }
            return changed == 1;
        } catch (BadSqlGrammarException ex) {
            if (!missingHandoffTable(ex)) throw ex;
            return false;
        }
    }

    private Map<String, Map<String, Object>> selectHandoffs(List<String> sessionIds) {
        Map<String, Map<String, Object>> results = new HashMap<>();
        try {
            for (int start = 0; start < sessionIds.size(); start += 500) {
                for (Map<String, Object> row : customerMessageMapper.selectHandoffs(
                        sessionIds.subList(start, Math.min(start + 500, sessionIds.size())))) {
                    results.put((String) row.remove("sessionId"), row);
                }
            }
        } catch (BadSqlGrammarException ex) {
            if (!missingHandoffTable(ex)) throw ex;
        }
        return results;
    }

    private boolean missingHandoffTable(BadSqlGrammarException ex) {
        return ex.getSQLException().getErrorCode() == 1146;
    }

    /**
     * 查询客服消息
     * 
     * @param id 客服消息主键
     * @return 客服消息
     */
    @Override
    public CustomerMessage selectCustomerMessageById(Long id)
    {
        return customerMessageMapper.selectCustomerMessageById(id);
    }

    /**
     * 查询客服消息列表
     * 
     * @param customerMessage 客服消息
     * @return 客服消息
     */
    @Override
    public List<CustomerMessage> selectCustomerMessageList(CustomerMessage customerMessage)
    {
        return customerMessageMapper.selectCustomerMessageList(customerMessage);
    }

    /**
     * 新增客服消息
     * 
     * @param customerMessage 客服消息
     * @return 结果
     */
    @Override
    public int insertCustomerMessage(CustomerMessage customerMessage)
    {
        customerMessage.setCreateTime(DateUtils.getNowDate());
        return customerMessageMapper.insertCustomerMessage(customerMessage);
    }

    /**
     * 修改客服消息
     * 
     * @param customerMessage 客服消息
     * @return 结果
     */
    @Override
    public int updateCustomerMessage(CustomerMessage customerMessage)
    {
        customerMessage.setUpdateTime(DateUtils.getNowDate());
        return customerMessageMapper.updateCustomerMessage(customerMessage);
    }

    /**
     * 批量删除客服消息
     * 
     * @param ids 需要删除的客服消息主键
     * @return 结果
     */
    @Override
    public int deleteCustomerMessageByIds(Long[] ids)
    {
        return customerMessageMapper.deleteCustomerMessageByIds(ids);
    }

    /**
     * 删除客服消息信息
     * 
     * @param id 客服消息主键
     * @return 结果
     */
    @Override
    public int deleteCustomerMessageById(Long id)
    {
        return customerMessageMapper.deleteCustomerMessageById(id);
    }

    // ============ 业务方法实现 ============

    /**
     * 用户发送消息给商家
     */
    @Override
    public CustomerMessage sendMessageToAdmin(Long userId, String userName, String userAvatar,
                                               String content, Integer messageType) {
        return sendMessageToAdmin(userId, userName, userAvatar, content, messageType, null);
    }
    
    /**
     * 用户发送消息给指定店铺主人
     */
    @Override
    @Transactional
    public CustomerMessage sendMessageToAdmin(Long userId, String userName, String userAvatar,
                                               String content, Integer messageType, Long receiverId) {
        CustomerMessage message = newBuyerMessage(userId, userName, userAvatar, content, messageType, receiverId);
        if (PLATFORM_SUPPORT_ID.equals(receiverId)) return startConsultation(message, "direct");
        customerMessageMapper.insertCustomerMessage(message);
        return message;
    }

    private CustomerMessage newBuyerMessage(Long userId, String userName, String userAvatar, String content,
                                            Integer messageType, Long receiverId) {
        CustomerMessage message = new CustomerMessage();
        // 如果指定了receiverId，生成包含receiverId的会话ID
        if (receiverId != null && receiverId > 0) {
            message.setSessionId("CS_" + userId + "_TO_" + receiverId);
            message.setReceiverId(receiverId);
        } else {
            message.setSessionId(generateSessionId(userId));
        }
        message.setSenderId(userId);
        message.setSenderType(CustomerMessage.SENDER_TYPE_USER);
        message.setSenderName(userName);
        message.setSenderAvatar(userAvatar);
        message.setReceiverType(CustomerMessage.SENDER_TYPE_ADMIN);
        message.setContent(content);
        message.setMessageType(messageType != null ? messageType : CustomerMessage.MESSAGE_TYPE_TEXT);
        message.setIsRead(0);
        message.setStatus(CustomerMessage.STATUS_NORMAL);
        message.setCreateTime(DateUtils.getNowDate());
        
        return message;
    }

    /**
     * 商家回复消息给用户
     */
    @Override
    @Transactional
    public CustomerMessage sendMessageToUser(String sessionId, Long adminId, String adminName,
                                              String content, Integer messageType, Long requestId) {
        if (sessionId.endsWith("_TO_" + PLATFORM_SUPPORT_ID)
                && (requestId == null || !adminId.equals(customerMessageMapper.lockHandoffOwner(sessionId, requestId)))) {
            throw new ServiceException("请先受理当前咨询，已办结或其他客服受理的咨询不能回复");
        }
        Long userId = extractUserIdFromSession(sessionId);
        CustomerMessage message = newReply(sessionId, userId, adminId, adminName, content, messageType);
        customerMessageMapper.insertCustomerMessage(message);
        return message;
    }

    private CustomerMessage newReply(String sessionId, Long userId, Long adminId, String adminName,
                                     String content, Integer messageType) {
        CustomerMessage message = new CustomerMessage();
        message.setSessionId(sessionId);
        message.setSenderId(adminId);
        message.setSenderType(CustomerMessage.SENDER_TYPE_ADMIN);
        message.setSenderName(adminName != null ? adminName : "客服");
        message.setReceiverId(userId);
        message.setReceiverType(CustomerMessage.SENDER_TYPE_USER);
        message.setContent(content);
        message.setMessageType(messageType != null ? messageType : CustomerMessage.MESSAGE_TYPE_TEXT);
        message.setIsRead(0);
        message.setStatus(CustomerMessage.STATUS_NORMAL);
        message.setCreateTime(DateUtils.getNowDate());
        
        return message;
    }

    /**
     * 获取用户的会话消息列表
     */
    @Override
    public List<CustomerMessage> getUserMessages(Long userId) {
        return getUserMessages(userId, null);
    }
    
    /**
     * 获取用户与指定接收者的消息列表
     */
    @Override
    public List<CustomerMessage> getUserMessages(Long userId, Long receiverId) {
        String sessionId;
        if (receiverId != null && receiverId > 0) {
            // 根据用户ID和接收者ID生成特定会话ID
            sessionId = "CS_" + userId + "_TO_" + receiverId;
        } else {
            sessionId = generateSessionId(userId);
        }
        return customerMessageMapper.selectMessagesBySessionId(sessionId, CustomerMessage.STATUS_NORMAL);
    }

    /**
     * 获取指定会话的消息列表
     */
    @Override
    public List<CustomerMessage> getSessionMessages(String sessionId) {
        return customerMessageMapper.selectMessagesBySessionId(sessionId, CustomerMessage.STATUS_NORMAL);
    }

    @Override
    public List<CustomerMessage> getAdminSessionMessages(String sessionId, Long adminId) {
        if (adminId == null) return getSessionMessages(sessionId);
        return customerMessageMapper.selectAdminSessionMessages(sessionId, CustomerMessage.STATUS_NORMAL, adminId);
    }

    @Override
    public boolean isAdminSessionOwned(String sessionId, Long adminId) {
        return adminId == null ? customerMessageMapper.selectLastMessageBySessionId(sessionId) != null
                : customerMessageMapper.existsAdminSessionForReceiver(sessionId, adminId);
    }

    /**
     * 获取用户的会话列表
     */
    @Override
    public List<Map<String, Object>> getUserSessionList(Long userId) {
        List<Map<String, Object>> sessions = customerMessageMapper.selectUserSessionList(userId);
        String platform = generateSessionId(userId) + "_TO_" + PLATFORM_SUPPORT_ID;
        for (Map<String, Object> session : sessions) {
            if (platform.equals(session.get("sessionId"))) {
                Map<String, Object> handoff = getUserHandoff(userId, PLATFORM_SUPPORT_ID);
                if (handoff != null) session.put("handoff", handoff);
            }
        }
        return sessions;
    }

    /**
     * 获取商家的所有会话列表（已废弃）
     */
    @Override
    public List<Map<String, Object>> getAdminSessionList() {
        return getAdminSessionList(null);
    }
    
    /**
     * 获取指定商家的会话列表（只获取发给该商家的消息）
     */
    @Override
    public List<Map<String, Object>> getAdminSessionList(Long adminId) {
        List<Map<String, Object>> sessions = customerMessageMapper.selectAdminSessionList(adminId);
        if (adminId != null && !PLATFORM_SUPPORT_ID.equals(adminId)) return sessions;
        Map<String, Map<String, Object>> handoffs = selectHandoffs(sessions.stream()
                .map(session -> (String) session.get("sessionId"))
                .filter(id -> id != null && id.endsWith("_TO_" + PLATFORM_SUPPORT_ID))
                .collect(Collectors.toList()));
        sessions.forEach(session -> {
            Map<String, Object> handoff = handoffs.get(session.get("sessionId"));
            if (handoff != null) session.put("handoff", handoff);
        });
        return sessions;
    }

    /**
     * 统计用户未读消息数量
     */
    @Override
    public Long countUnreadByUserId(Long userId) {
        return customerMessageMapper.countUnreadByUserId(userId);
    }

    /**
     * 统计商家未读消息数量
     */
    @Override
    public Long countUnreadByAdmin(Long adminId) {
        return customerMessageMapper.countUnreadByAdmin(adminId);
    }

    /**
     * 标记会话消息为已读
     */
    @Override
    public int markAsRead(String sessionId, Integer receiverType, Long throughId) {
        return customerMessageMapper.markAsRead(sessionId, receiverType, null, throughId);
    }

    @Override
    public int markAdminSessionAsRead(String sessionId, Long adminId, Long throughId) {
        if (adminId != null && !isAdminSessionOwned(sessionId, adminId)) return 0;
        return customerMessageMapper.markAsRead(sessionId, CustomerMessage.SENDER_TYPE_ADMIN, adminId, throughId);
    }

    /**
     * 生成会话ID
     */
    @Override
    public String generateSessionId(Long userId) {
        return "CS_" + userId;
    }

    /**
     * 从会话ID中提取用户ID
     * 支持格式: CS_{userId} 或 CS_{userId}_TO_{receiverId}
     */
    private Long extractUserIdFromSession(String sessionId) {
        if (sessionId != null && sessionId.startsWith("CS_")) {
            try {
                String idPart = sessionId.substring(3);
                // 处理新格式 CS_{userId}_TO_{receiverId}
                if (idPart.contains("_TO_")) {
                    idPart = idPart.split("_TO_")[0];
                }
                return Long.parseLong(idPart);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }
}
