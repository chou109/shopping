package com.neuedu.system.demoai;

import com.neuedu.common.annotation.RateLimiter;
import com.neuedu.common.core.domain.AjaxResult;
import com.neuedu.common.enums.LimitType;
import com.neuedu.common.exception.ServiceException;
import com.neuedu.system.demoai.assistant.GogoAssistantService;
import com.neuedu.system.mapper.DashboardMapper;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class BusinessReviewController {
    private final DashboardMapper dashboard;
    private final GogoAssistantService gogo;

    @PostMapping("/platform/ai/business-review")
    @PreAuthorize("hasAuthority('admin')")
    @RateLimiter(count = 12, limitType = LimitType.IP)
    public AjaxResult review(@RequestParam int days) {
        if (days != 7 && days != 30) return AjaxResult.error("请选择近 7 天或 30 天");
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(days - 1L);
        LocalDate previous = start.minusDays(days);
        List<Map<String, Object>> totals = dashboard.reviewPeriods(previous, start, today);
        Period current = period(totals, "current", start, today);
        Period before = period(totals, "previous", previous, start.minusDays(1));
        if (current.orders == 0 && before.orders == 0) {
            return AjaxResult.success(new Review(current, before, null, "两个时段都没有订单，暂不生成解读。"));
        }
        if (current.orders == 0) {
            return AjaxResult.success(new Review(current, before, null, "本期还没有订单，今天尚未结束。可以查看上期全部订单，核对下单日期分布。"));
        }

        // 具体数值和明细留在平台，模型只接收各项变化方向，避免它重算金额和比例。
        Map<String, String> trends = new LinkedHashMap<>();
        trends.put("销售额", change(current.sales, before.sales));
        trends.put("全部订单数", change(current.orders, before.orders));
        trends.put("计入销售额的订单数", change(current.paidOrders, before.paidOrders));
        trends.put("已退款订单数", change(current.refunds, before.refunds));
        try {
            String note = gogo.draft("你在为商城运营写经营看板的核查建议。资料是本期与上一等长时段相比的变化方向。"
                    + "两期均按下单日统计，本期包含尚未结束的今天。销售额只计成交订单。"
                    + "运营可以点击两期各自的全部订单、成交订单、已退款订单，查看下单时间、订单金额、件数和当前状态。"
                    + "请围绕下列核查重点，说明应点开哪些订单，看哪些字段，可以验证什么。只提建议，不臆测结果。"
                    + "不得给出数字、比率、零值或具体金额，不得虚构原因。限两句话，八十字。核查重点：" + focus(current, before), trends, 180);
            if (!note.matches("(?s).*(?:[0-9０-９%％¥￥]|增长率|退款金额|为零).*")) {
                return AjaxResult.success(new Review(current, before, note, null));
            }
        } catch (ServiceException ignored) {
            // 模型不可用时仍然提供准确的两期指标和订单入口。
        }
        return AjaxResult.success(new Review(current, before, null, "暂时没有可用的 AI 解读，仍可查看两期数据和明细。"));
    }

    private static String focus(Period current, Period before) {
        if (current.orders > before.orders && current.paidOrders < before.paidOrders) {
            return "下单增加但成交减少，检查本期全部订单中待付款或已取消订单是否集中在某几个下单日。";
        }
        if (current.refunds > before.refunds) {
            return "已退款订单增加，核对本期已退款订单的下单日分布，再查是否集中在少数大额订单。";
        }
        if (current.paidOrders > 0 && before.paidOrders > 0) {
            return "对照两期成交订单的金额与件数，检查销售额是否受少数大额订单影响。";
        }
        return "查看本期全部订单中各下单日的订单状态分布，关注待付款、取消和退款。";
    }

    private static String change(long a, long b) {
        return change(BigDecimal.valueOf(a), BigDecimal.valueOf(b));
    }

    private static String change(BigDecimal a, BigDecimal b) {
        if (b.signum() == 0) return a.signum() == 0 ? "两期均为零" : "上期为零，本期有记录";
        if (a.signum() == 0) return "本期降为零";
        int compare = a.compareTo(b);
        return compare > 0 ? "增加" : compare < 0 ? "减少" : "持平";
    }

    private static Period period(List<Map<String, Object>> totals, String key, LocalDate start, LocalDate end) {
        for (Map<String, Object> row : totals) {
            if (key.equals(row.get("periodName"))) {
                return new Period(start.toString(), end.toString(), ((Number) row.get("orders")).longValue(),
                        ((Number) row.get("paidOrders")).longValue(), new BigDecimal(row.get("sales").toString()),
                        ((Number) row.get("refunds")).longValue());
            }
        }
        return new Period(start.toString(), end.toString(), 0, 0, BigDecimal.ZERO, 0);
    }

    @Value
    static class Period {
        String start;
        String end;
        long orders;
        long paidOrders;
        BigDecimal sales;
        long refunds;
    }

    @Value
    static class Review {
        Period current;
        Period previous;
        String note;
        String notice;
    }
}
