package com.neuedu.system.controller;

import com.neuedu.common.core.domain.entity.SysUser;
import com.neuedu.common.core.domain.model.LoginUser;
import com.neuedu.system.domain.CustomerMessage;
import com.neuedu.system.mapper.CustomerMessageMapper;
import com.neuedu.system.service.ICustomerMessageService;
import com.neuedu.system.service.impl.CustomerMessageServiceImpl;
import org.junit.After;
import org.junit.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class CustomerMessageControllerOwnershipTest {
    @After
    public void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test(expected = AccessDeniedException.class)
    public void merchantCannotReadPlatformInbox() {
        setCurrentUser(42L, "merchant");
        controllerFor((method, args) -> { throw new AssertionError("Inbox must not be accessed"); }).getAdminSessions();
    }

    @Test(expected = AccessDeniedException.class)
    public void consumerCannotAcceptPlatformHandoff() {
        setCurrentUser(42L, "user");
        controllerFor((method, args) -> { throw new AssertionError("Handoff must not be changed"); })
                .updateHandoff("CS_9_TO_1", 101L, Collections.singletonMap("state", "in_progress"));
    }

    @Test
    public void platformOperatorCanReplyToLegacySessionWithTheirOwnIdentity() {
        setCurrentUser(12L, "admin");
        CustomerMessageController controller = controllerFor((method, args) -> {
            assertEquals("CS_9_TO_99", args[0]);
            if ("isAdminSessionOwned".equals(method)) {
                assertNull(args[1]);
                return true;
            }
            assertEquals("sendMessageToUser", method);
            assertEquals(12L, args[1]);
            return new CustomerMessage();
        });

        Map<String, Object> reply = new HashMap<>();
        reply.put("sessionId", "CS_9_TO_99");
        reply.put("content", "您好");
        assertEquals(200, controller.adminReplyMessage(reply).get("code"));
    }

    @Test
    public void newConsultationsBelongToPlatformQueue() {
        setCurrentUser(42L, "user");
        CustomerMessageController controller = controllerFor((method, args) -> {
            assertEquals("sendMessageToAdmin", method);
            assertEquals(42L, args[0]);
            assertEquals(1L, args[5]);
            return new CustomerMessage();
        });

        Map<String, Object> message = new HashMap<>();
        message.put("content", "咨询");
        message.put("receiverId", 99);
        assertEquals(500, controller.userSendMessage(message).get("code"));
        assertEquals(200, controller.userSendMessage(Collections.singletonMap("content", "咨询")).get("code"));
    }

    @Test
    public void directAndGogoConsultationsCreateRequestsFromStoredMessages() {
        java.util.List<String> sources = new java.util.ArrayList<>();
        CustomerMessageMapper mapper = proxy(CustomerMessageMapper.class, (method, args) -> {
            if ("insertCustomerMessage".equals(method)) {
                ((CustomerMessage) args[0]).setId(101L);
            } else {
                assertEquals("openHandoff", method);
                assertEquals("CS_9_TO_1", args[0]);
                assertEquals(101L, args[1]);
                sources.add((String) args[2]);
            }
            return 1;
        });
        CustomerMessageServiceImpl service = new CustomerMessageServiceImpl(mapper, null, null, null, null);
        service.sendMessageToAdmin(9L, "顾客", null, "咨询", 1, 1L);
        service.sendHandoff(9L, "顾客", "逛逛摘要");
        assertEquals(java.util.Arrays.asList("direct", "gogo"), sources);
    }

    @Test(expected = com.neuedu.common.exception.ServiceException.class)
    public void onlyAssignedAgentCanReply() {
        CustomerMessageMapper mapper = proxy(CustomerMessageMapper.class, (method, args) -> {
            assertEquals("lockHandoffOwner", method);
            return 42L;
        });
        new CustomerMessageServiceImpl(mapper, null, null, null, null)
                .sendMessageToUser("CS_9_TO_1", 13L, "客服", "回复", 1, 101L);
    }

    @Test
    public void handoffReportsStaleRequestAndUsesAuthenticatedOperator() {
        setCurrentUser(12L, "admin");
        CustomerMessageMapper mapper = proxy(CustomerMessageMapper.class, (method, args) -> {
            if ("selectLastMessageBySessionId".equals(method)) return new CustomerMessage();
            assertEquals("transitionHandoff", method);
            assertEquals(101L, args[1]);
            assertEquals("resolved", args[2]);
            assertEquals(12L, args[3]);
            assertEquals("已答复", args[4]);
            assertEquals(102L, args[5]);
            return 0;
        });
        CustomerMessageController controller = new CustomerMessageController(
                new CustomerMessageServiceImpl(mapper, null, null, null, null));
        Map<String, String> body = new HashMap<>();
        body.put("state", "resolved");
        body.put("resolution", "已答复");
        body.put("throughId", "102");
        body.put("actorId", "77");

        assertEquals(409, controller.updateHandoff("CS_9_TO_1", 101L, body).get("code"));
    }

    private static CustomerMessageController controllerFor(ServiceCall messages) {
        return new CustomerMessageController(proxy(ICustomerMessageService.class, messages));
    }

    private static void setCurrentUser(Long userId, String client) {
        SysUser user = new SysUser();
        user.setUserName("test-user");
        LoginUser loginUser = new LoginUser(userId, null, user, Collections.emptySet());
        loginUser.setClientType(client);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null, Collections.emptyList()));
    }

    private interface ServiceCall {
        Object invoke(String method, Object[] args);
    }

    private static <T> T proxy(Class<T> type, ServiceCall call) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (instance, method, args) -> call.invoke(method.getName(), args)));
    }
}
