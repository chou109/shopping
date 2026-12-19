package com.neuedu.system.demoai;

import com.neuedu.common.annotation.RateLimiter;
import com.neuedu.common.core.domain.AjaxResult;
import com.neuedu.common.enums.LimitType;
import com.neuedu.common.exception.ServiceException;
import com.neuedu.system.demoai.assistant.GogoAssistantService;
import com.neuedu.system.domain.Shop;
import com.neuedu.system.service.impl.MerchantShopAccess;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RestController
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('merchant')")
public class MerchantCopyController {
    private final MerchantShopAccess shops;
    private final GogoAssistantService gogo;
    private static final Pattern NUMBERS = Pattern.compile("\\d+(?:\\.\\d+)?");
    private static final Pattern UNSUPPORTED = Pattern.compile("全网最低|全网第一|绝对安全|永久有效|零风险|包邮|无条件退|[¥￥]|<[^>]+>");

    @PostMapping("/merchant/ai/product-copy")
    @RateLimiter(count = 12, limitType = LimitType.IP)
    public AjaxResult suggest(@RequestBody CopyInput input) {
        Long shopId = activeShop();
        input.validate();
        String result = gogo.draft("你是商品资料编辑。只重排和压缩资料，逐条保留有依据的事实。第一行是简要描述，32字内，"
                + "第二行是详细说明，只写一到两句，80字内。不输出字段名、列表、引号。每个属性、形容词和使用场景都必须能在原文中找到，"
                + "不用近义词扩展卖点。严禁推断手感、安全、性能、质量、适用人群、场景、功效或承诺。"
                + "不得新加数字、认证、价格、销量、物流、售后。省去空话、重复和缺失信息，不写最高级词。", input, 340);
        if (!shopId.equals(activeShop())) throw new ServiceException("店铺信息有变化，请重新打开商品");
        return AjaxResult.success(parse(result, input));
    }

    private Long activeShop() {
        Shop shop = shops.requireShop();
        if (!Integer.valueOf(1).equals(shop.getStatus())) throw new ServiceException("店铺未营业，暂时无法生成文案");
        return shop.getId();
    }

    static Copy parse(String text, CopyInput input) {
        String[] parts = text.trim().split("\\r?\\n", 2);
        String title = parts[0].replaceFirst("^(简要描述|副标题)[：:]\\s*", "").trim();
        String detail = parts.length == 2 ? parts[1].trim().replaceFirst("^(商品说明|详细说明|商品详情)[：:]\\s*", "").trim() : "";
        if (title.isEmpty() || title.length() > 100 || detail.isEmpty() || UNSUPPORTED.matcher(text).find()) {
            throw new ServiceException("文案中有待核实的内容或格式不完整，请补充卖点后重试");
        }
        String source = String.join("\n", input.name, input.subTitle, input.detail, input.specifications, input.notes);
        if (!numbers(source).containsAll(numbers(text))) {
            throw new ServiceException("文案含有资料外的数字，请核实规格后重试");
        }
        return new Copy(title, detail);
    }

    private static Set<String> numbers(String text) {
        Set<String> values = new HashSet<>();
        Matcher matches = NUMBERS.matcher(text);
        while (matches.find()) values.add(matches.group());
        return values;
    }

    @Data
    public static class CopyInput {
        private String name;
        private String subTitle;
        private String specifications;
        private String detail;
        private String notes;

        void validate() {
            name = field(name, 60);
            subTitle = field(subTitle, 100);
            specifications = field(specifications, 1500);
            detail = field(detail, 4000);
            notes = field(notes, 300);
            if (name.isEmpty() || (subTitle + specifications + detail + notes).isEmpty()) {
                throw new ServiceException("请填写商品名称，并至少提供一项卖点、描述或规格");
            }
        }

        private String field(String text, int maxLength) {
            String value = text == null ? "" : text.trim();
            if (value.length() > maxLength) throw new ServiceException("商品资料过长，请精简后重试");
            return value;
        }
    }

    @Value
    static class Copy {
        String subTitle;
        String detail;
    }
}
