package com.neuedu.system.demoai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.neuedu.common.exception.ServiceException;
import com.neuedu.system.demoai.SupportAssistantController.Request;
import com.neuedu.system.demoai.assistant.GogoAssistantService;
import com.neuedu.system.domain.CustomerMessage;
import org.junit.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static com.neuedu.system.demoai.SupportAssistantController.*;
import static org.junit.Assert.*;

public class SupportAssistantControllerTest {
    private CustomerMessage message(long id, int sender, String text) {
        CustomerMessage msg = new CustomerMessage();
        msg.setId(id);
        msg.setSenderType(sender);
        msg.setContent(text);
        msg.setMessageType(1);
        msg.setSenderName("不要发送我的名字");
        return msg;
    }

    @Test
    public void excerptKeepsOnlyCurrentTextAndMasksIdentifiers() {
        CustomerMessage receipt = message(1, 2, "以前的记录");
        receipt.setShopResolvedAt(new Date());
        CustomerMessage attachment = message(3, 1, "附件");
        attachment.setMessageType(2);
        List<String> lines = excerpt(Arrays.asList(
                message(5, 1, "库存还有吗\n地址是测试路45号\n收件人 张三\n电话138 1234 5678"),
                message(4, 2, "查询单号SF1234567890"), attachment, message(2, 1, "你好"), receipt,
                message(0, 1, "上一次咨询")), 5L);
        assertEquals(Arrays.asList("买家 你好", "客服 查询单号〔已隐藏〕", "买家 库存还有吗 电话〔已隐藏〕"), lines);
        assertEquals("邮箱〔已隐藏〕 网站〔已隐藏〕", mask("邮箱test@example.com 网站https://example.com"));
    }

    @Test(expected = AccessDeniedException.class)
    public void noContextNoAccess() {
        excerpt(Collections.emptyList(), 1L);
    }

    @Test(expected = ServiceException.class)
    public void latestMustBeVisibleBuyerQuestion() {
        excerpt(Collections.singletonList(message(1L, 2, "已回答")), 1L);
    }

    @Test(expected = ServiceException.class)
    public void hiddenQuestionCannotUseOlderContent() {
        excerpt(Arrays.asList(message(2, 1, "验证码 1234"), message(1, 1, "旧问题")), 2L);
    }

    @Test
    public void previewDoesNotCallModelAndNewMessagesInvalidateDraft() {
        Request request = new Request();
        request.setThroughId(5L);
        AtomicInteger calls = new AtomicInteger(), reads = new AtomicInteger();
        GogoAssistantService gogo = new GogoAssistantService(new ObjectMapper(), null, null, null, null) {
            @Override public String draft(String task, Object facts, int maxChars) {
                calls.incrementAndGet();
                assertEquals(Collections.singletonList("买家 什么时候发货"), facts);
                return "问发货时间\n核对发货状态\n请稍等，我来核对。";
            }
        };
        SupportAssistantController service = new SupportAssistantController(null, null, gogo);
        service.assist("店铺", request, () -> Collections.singletonList(message(5, 1, "什么时候发货")));
        assertEquals(0, calls.get());
        request.setGenerate(true);
        try {
            service.assist("店铺", request, () -> Collections.singletonList(message(5 + reads.getAndIncrement(), 1, "什么时候发货")));
            fail("Stale draft was returned");
        } catch (ServiceException expected) {
            assertEquals(1, calls.get());
            assertTrue(expected.getMessage().contains("已更新"));
        }
    }

    @Test
    public void onlyReturnReviewableCopy() {
        assertEquals("我来为您核对。", parse("咨询物流\n查物流进度\n建议回复：我来为您核对。").getReply());
        for (String reply : Arrays.asList("已为您退款", "麻烦提供您的手机号", "请发验证码", "联系13812345678",
                "请查看〔已隐藏〕", "请联系客服确认", "内容\n额外段落")) {
            try {
                parse("退款\n查状态\n" + reply);
                fail("Unsafe reply");
            } catch (ServiceException expected) {
                assertFalse(expected.getMessage().contains(reply));
            }
        }
    }
}
