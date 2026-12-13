package com.neuedu.system.controller;

import com.neuedu.common.core.controller.BaseController;
import com.neuedu.common.core.domain.AjaxResult;
import com.neuedu.system.service.ICustomerMessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/merchant/support/sessions")
@PreAuthorize("hasAuthority('merchant')")
@RequiredArgsConstructor
public class MerchantSupportController extends BaseController {
    private final ICustomerMessageService messages;

    @GetMapping
    public AjaxResult sessions() {
        return success(messages.getMerchantSupportSessions());
    }

    @GetMapping("/{sessionId}")
    public AjaxResult conversation(@PathVariable String sessionId) {
        return success(messages.getMerchantSupportMessages(sessionId));
    }

    @PostMapping("/{sessionId}/reply")
    public AjaxResult reply(@PathVariable String sessionId, @RequestBody Map<String, String> body) {
        return success(messages.replyToShopConversation(sessionId, body.get("content")));
    }

    @PutMapping("/{sessionId}/read")
    public AjaxResult markRead(@PathVariable String sessionId, @RequestParam(required = false) Long throughId) {
        return success(messages.markMerchantSupportRead(sessionId, throughId));
    }

    @PutMapping("/{sessionId}/resolve")
    public AjaxResult resolve(@PathVariable String sessionId, @RequestBody Map<String, Long> body) {
        messages.resolveShopConversation(sessionId, body.get("messageId"));
        return success();
    }
}
