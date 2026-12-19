package com.neuedu.system.demoai;

import com.neuedu.common.annotation.RateLimiter;
import com.neuedu.common.core.controller.BaseController;
import com.neuedu.common.core.domain.AjaxResult;
import com.neuedu.common.enums.LimitType;
import com.neuedu.common.exception.ServiceException;
import com.neuedu.system.demoai.assistant.GogoAssistantService;
import com.neuedu.system.domain.CustomerMessage;
import com.neuedu.system.mapper.CustomerMessageMapper;
import com.neuedu.system.service.impl.MerchantShopAccess;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;
import java.util.regex.Pattern;

@RestController
@RequiredArgsConstructor
public class SupportAssistantController extends BaseController {
    private final CustomerMessageMapper messages;
    private final MerchantShopAccess shops;
    private final GogoAssistantService gogo;
    private static final Pattern PRIVATE_LINE = Pattern.compile("收件人|收货人|联系人|姓名|我叫|我姓|住址|家庭地址|地址[是为：:]|省.{0,10}市|[街路巷号]\\s*\\d+|\\d+\\s*(?:号楼|栋|单元|室)|验证码|密码|密钥|微信号|银行卡");
    private static final Pattern IDENTIFIER = Pattern.compile("(?i)(?:https?://|www\\.)\\S+|[\\w.+-]+@[\\w.-]+|[a-z0-9_-]{8,}|[a-z]{0,5}\\+?\\d(?:[\\s()-]*\\d){3,}[a-z]?");
    private static final Pattern COMMITMENT = Pattern.compile("已(经)?(为您|给您|帮您|帮你|为你)?(退款|赔付|取消|发货|安排|办理|批准|审核通过|处理完成)|保证|一定会|验证码|密码|加微信|私下转账|(?:提供|告知|发来|发送).{0,12}(?:手机号|电话|订单号|证件|地址|微信|邮箱)");

    @PostMapping("/merchant/support/sessions/{sessionId}/assistant")
    @PreAuthorize("hasAuthority('merchant')")
    @RateLimiter(count = 24, limitType = LimitType.IP)
    public AjaxResult merchant(@PathVariable String sessionId, @RequestBody Request request) {
        return assist("店铺", request, () ->
                messages.selectAssistantMessages(sessionId, shops.requireShop().getId(), null, null));
    }

    @PostMapping("/platform/support/sessions/{sessionId}/assistant")
    @PreAuthorize("hasAuthority('admin')")
    @RateLimiter(count = 24, limitType = LimitType.IP)
    public AjaxResult platform(@PathVariable String sessionId, @RequestBody Request request) {
        if (request.requestId == null) return error("请先受理本次咨询");
        return assist("平台", request, () ->
                messages.selectAssistantMessages(sessionId, null, request.requestId, getUserId()));
    }

    AjaxResult assist(String role, Request request, Supplier<List<CustomerMessage>> read) {
        List<String> lines = excerpt(read.get(), request.throughId);
        if (!request.generate) return success(lines);

        String question = lines.get(lines.size() - 1);
        boolean refundHelp = (question.contains("退货") || question.contains("退款"))
                && question.matches(".*(哪里|哪儿|怎么|如何|入口|申请|从哪).*");
        String instruction = refundHelp
                ? "请直接回答咨询。第三行必须说明：打开“我的订单”找到对应订单，若有“申请退款”按钮可按提示提交，是否可申请以订单页为准。"
                : "买家已在和你交谈，不让其再联系客服。只围绕买家的实际问题，信息不足时只问一个直接相关的非敏感问题，禁止引入对话之外的商品属性。";
        String text = gogo.draft("你是当前对话中负责接待的" + role + "客服。只输出三行纯文本，行间只用一个换行，不写标题、编号或前缀。"
                + "第一行概括买家想解决的问题。第二行明确客服下一步应核对什么。第三行从当前客服本人角度用第一人称直接回复买家，"
                + "最多两句话。" + instruction
                + "没有订单系统数据，不能断言买家已下单、付款、发货等状态，也不能虚构政策、流程、处理时限或原因。"
                + "不能承诺结果、赔付或使用站外渠道。第三行禁止使用“我会”“我们会”“可以为您”“已经为您”“马上处理”等承诺措辞，"
                + "只能说明当前能核对的事项或请买家补充非敏感信息。不索取姓名、联系方式、订单号、地址、密码或验证码。", lines, 400);
        if (!lines.equals(excerpt(read.get(), request.throughId))) throw stale();
        return success(parse(text));
    }

    static List<String> excerpt(List<CustomerMessage> newestFirst, Long throughId) {
        if (newestFirst.isEmpty()) throw new AccessDeniedException("当前会话不可协助，请检查会话归属或受理状态");
        CustomerMessage latest = newestFirst.get(0);
        if (throughId == null || !throughId.equals(latest.getId()) || !latest.isFromUser()) throw stale();
        List<String> lines = new ArrayList<>();
        for (CustomerMessage message : newestFirst) {
            if (message.getShopResolvedAt() != null) break;
            String content = CustomerMessage.MESSAGE_TYPE_TEXT.equals(message.getMessageType()) && message.getContent() != null
                    ? mask(message.getContent()) : "";
            if (content.isEmpty() && message == latest) throw new ServiceException("最新消息缺少可用的文字内容，请直接回复买家");
            if (!content.isEmpty()) lines.add((message.isFromUser() ? "买家 " : "客服 ") + content);
        }
        Collections.reverse(lines);
        return lines;
    }

    private static ServiceException stale() {
        return new ServiceException("会话已更新，请查看最新消息后重试");
    }

    static String mask(String raw) {
        StringBuilder value = new StringBuilder();
        for (String line : raw.split("\\R")) {
            if (PRIVATE_LINE.matcher(line).find()) continue;
            String clean = IDENTIFIER.matcher(line).replaceAll("〔已隐藏〕").trim();
            if (!clean.isEmpty()) value.append(clean).append(' ');
        }
        String text = value.toString().trim();
        return text.length() > 240 ? text.substring(0, 240) + "…" : text;
    }

    static Suggestion parse(String text) {
        String[] parts = text.trim().split("\\R+");
        if (parts.length != 3) throw new ServiceException("回复建议不完整，请重试或手动回复");
        for (int i = 0; i < parts.length; i++) {
            parts[i] = parts[i].trim().replaceFirst("^(买家诉求|诉求|待确认|待核实|建议回复|回复)[：:]\\s*", "");
            if (parts[i].isEmpty()) throw new ServiceException("回复建议不完整，请重试或手动回复");
        }
        String reply = parts[2];
        if (COMMITMENT.matcher(reply).find() || !mask(reply).equals(reply) || reply.contains("〔已隐藏〕")
                || reply.contains("联系客服")) {
            throw new ServiceException("建议中有待核实的信息，请手动回复");
        }
        return new Suggestion(parts[0], parts[1], reply);
    }

    @Data
    public static class Request {
        private Long throughId;
        private Long requestId;
        private boolean generate;
    }

    @Value
    static class Suggestion {
        String summary;
        String check;
        String reply;
    }
}
