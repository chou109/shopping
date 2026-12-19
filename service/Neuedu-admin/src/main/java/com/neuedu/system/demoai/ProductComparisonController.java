package com.neuedu.system.demoai;

import com.neuedu.common.annotation.RateLimiter;
import com.neuedu.common.core.domain.AjaxResult;
import com.neuedu.common.enums.LimitType;
import com.neuedu.common.exception.ServiceException;
import com.neuedu.system.demoai.assistant.GogoAssistantService;
import com.neuedu.system.domain.Product;
import com.neuedu.system.mapper.ProductMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class ProductComparisonController {
    private final ProductMapper products;
    private final GogoAssistantService gogo;

    @PostMapping("/ai/compare")
    @PreAuthorize("hasAuthority('user')")
    @RateLimiter(count = 12, limitType = LimitType.IP)
    public AjaxResult compare(@RequestBody Selection selection) {
        List<Long> ids = selection.getIds();
        BigDecimal budget = selection.getBudget();
        if (ids == null || ids.size() < 2 || ids.size() > 3 || ids.stream().anyMatch(id -> id == null || id <= 0)
                || new HashSet<>(ids).size() != ids.size()
                || !Arrays.asList("主要区别", "预算优先", "购买前要确认什么").contains(selection.getFocus())
                || (budget != null && (budget.signum() <= 0 || budget.scale() < 0 || budget.scale() > 2
                || budget.compareTo(new BigDecimal("99999999.99")) > 0))) {
            return AjaxResult.error("请选 2 至 3 件不同商品，并检查预算和对比侧重");
        }

        List<Offer> offers = offers(ids);
        String advice;
        if (offers.stream().noneMatch(offer -> offer.stock != null && offer.stock > 0 && offer.price != null
                && (budget == null || offer.price.compareTo(budget) <= 0))) {
            advice = "没有同时满足预算和有货条件的商品。可以调整预算或更换商品再比。";
        } else {
            advice = gogo.draft("你是逛逛导购。针对“" + selection.getFocus() + "”比较这些商品。"
                    + (budget == null ? "未限定预算。" : "单件预算上限为" + budget.toPlainString() + "元。")
                    + "先明确哪个选择更合适，再简短说明各款取舍。只推荐有库存且不超预算的选项。"
                    + "不得从型号、售价或宣传语猜测性能、质量、评价或服务。规格不足请列出购买前要问店家的关键问题。"
                    + "使用商品简称，不写内部编号。分两三段，控制在 180 字左右。", offers, 360);
            if (!offers.equals(offers(ids))) {
                return AjaxResult.error("商品信息刚刚有变化，请刷新对比后重试");
            }
        }
        return AjaxResult.success(new Comparison(offers, advice));
    }

    private List<Offer> offers(List<Long> ids) {
        List<Offer> result = new ArrayList<>();
        for (Long id : ids) {
            Product product = products.selectPublicProductOffer(id);
            if (product == null) throw new ServiceException("商品已下架或店铺已停业，请重新选择");
            result.add(new Offer(id, product.getName(), product.getPrice(), product.getStock(),
                    product.getSubTitle(), excerpt(product.getSpecificationsText()), excerpt(product.getDescriptionText())));
        }
        return result;
    }

    private String excerpt(String text) {
        return text == null || text.length() <= 500 ? text : text.substring(0, 500) + "…";
    }

    @Data
    public static class Selection {
        private List<Long> ids;
        private BigDecimal budget;
        private String focus;
    }

    @Value
    static class Offer {
        Long id;
        String name;
        BigDecimal price;
        Long stock;
        String subTitle;
        String specificationsText;
        String descriptionText;
    }

    @Value
    static class Comparison {
        List<Offer> offers;
        String advice;
    }
}
