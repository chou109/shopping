package com.neuedu.system.controller;

import com.neuedu.common.core.controller.BaseController;
import com.neuedu.common.core.domain.AjaxResult;
import com.neuedu.common.core.page.TableDataInfo;
import com.neuedu.common.exception.ServiceException;
import com.neuedu.system.mapper.DashboardMapper;
import com.neuedu.system.service.IProductService;
import com.neuedu.system.service.IShopService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/system/dashboard")
@PreAuthorize("hasAuthority('admin')")
@Tag(name = "平台经营看板")
@RequiredArgsConstructor
public class DashboardController extends BaseController {
    private final DashboardMapper dashboard;
    private final IProductService products;
    private final IShopService shops;

    private static final List<String> GROUPS = Arrays.asList("10", "20", "30", "40", "50", "60", "refunded");

    @GetMapping("/statistics")
    public AjaxResult getStatistics() {
        Map<String, Object> summary = dashboard.summary();
        summary.put("role", "admin");
        return success(summary);
    }

    @GetMapping("/stats-cards")
    public AjaxResult getStatsCards() {
        Map<String, Object> summary = dashboard.summary();
        BigDecimal sales = new BigDecimal(summary.get("totalSales").toString());
        return success(Arrays.asList(
                createStatsCard("总商品数", summary.get("totalProducts").toString(), "ShoppingCart", "#3154c9"),
                createStatsCard("订单数量", summary.get("totalOrders").toString(), "List", "#087665"),
                createStatsCard("销售总额", "¥" + sales.setScale(2, RoundingMode.HALF_UP), "Money", "#a84c17"),
                createStatsCard("店铺数量", summary.get("totalShops").toString(), "Shop", "#654aba")
        ));
    }

    @GetMapping("/sales-trend")
    public AjaxResult getSalesTrend(@RequestParam(defaultValue = "week") String timeRange) {
        int days;
        switch (timeRange) {
            case "month": days = 30; break;
            case "quarter": days = 90; break;
            case "year": days = 365; break;
            default: days = 7;
        }
        LocalDate start = LocalDate.now().minusDays(days - 1L);
        return success(salesTrend(start, days, dashboard.salesTrend(start)));
    }

    static Map<String, Object> salesTrend(LocalDate start, int days, List<Map<String, Object>> rows) {
        Map<String, Map<String, Object>> byDay = new HashMap<>();
        for (Map<String, Object> row : rows) byDay.put(row.get("saleDate").toString(), row);
        List<String> dates = new ArrayList<>();
        List<Object> amounts = new ArrayList<>();
        List<Object> counts = new ArrayList<>();
        for (int i = 0; i < days; i++) {
            String day = start.plusDays(i).toString();
            Map<String, Object> row = byDay.getOrDefault(day, Collections.emptyMap());
            dates.add(day);
            amounts.add(row.getOrDefault("amount", BigDecimal.ZERO));
            counts.add(row.getOrDefault("orders", 0));
        }
        Map<String, Object> result = new HashMap<>();
        result.put("dates", dates);
        result.put("amounts", amounts);
        result.put("orderCounts", counts);
        return result;
    }

    @GetMapping("/hot-products")
    public AjaxResult getHotProducts(@RequestParam(defaultValue = "5") int limit) {
        return success(products.selectHotProductList(Math.min(50, Math.max(1, limit))));
    }

    @GetMapping("/recent-orders")
    public AjaxResult getRecentOrders(@RequestParam(defaultValue = "5") int limit) {
        return success(dashboard.orderRows("all", null, null, null, Math.min(50, Math.max(1, limit))));
    }

    @GetMapping("/orders")
    public TableDataInfo orders(@RequestParam(defaultValue = "all") String group,
                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day,
                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDay,
                                @RequestParam(required = false) String orderNo) {
        if (!"all".equals(group) && !"sales".equals(group) && !GROUPS.contains(group)) {
            throw new ServiceException("请选择有效的订单状态");
        }
        if (endDay != null && (day == null || endDay.isBefore(day) || endDay.isAfter(day.plusDays(29)))) {
            throw new ServiceException("请选择不超过 30 天的有效日期范围");
        }
        startPage();
        return getDataTable(dashboard.orderRows(group, day, endDay, orderNo, null));
    }

    @GetMapping("/category-stats")
    public AjaxResult getCategoryStats() {
        return success(dashboard.categoryStats());
    }

    @GetMapping("/order-status-distribution")
    public AjaxResult getOrderStatusDistribution() {
        Map<String, Object> counts = new HashMap<>();
        for (Map<String, Object> row : dashboard.orderDistribution()) {
            counts.put(row.get("statusGroup").toString(), row.get("orders"));
        }
        String[] labels = {"待付款", "待发货", "待收货", "待评价", "交易完成", "已取消", "已退款"};
        String[] colors = {"#b6751e", "#3154c9", "#7257c3", "#268790", "#178355", "#77829b", "#c44940"};
        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = 0; i < GROUPS.size(); i++) {
            String key = GROUPS.get(i);
            Map<String, Object> item = new HashMap<>();
            item.put("group", key);
            item.put("name", labels[i]);
            item.put("color", colors[i]);
            item.put("value", counts.getOrDefault(key, 0));
            result.add(item);
        }
        return success(result);
    }

    @GetMapping("/my-shop")
    public AjaxResult getMyShop() {
        return success(shops.selectShopByUserId(getUserId()));
    }

    static Map<String, Object> createStatsCard(String title, String value, String icon, String color) {
        Map<String, Object> card = new HashMap<>();
        card.put("title", title);
        card.put("value", value);
        card.put("icon", icon);
        card.put("color", color);
        return card;
    }
}
