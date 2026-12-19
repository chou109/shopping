package com.neuedu.system.demoai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.neuedu.common.core.domain.AjaxResult;
import com.neuedu.common.exception.ServiceException;
import com.neuedu.system.demoai.ProductComparisonController.Comparison;
import com.neuedu.system.demoai.ProductComparisonController.Selection;
import com.neuedu.system.demoai.assistant.GogoAssistantService;
import com.neuedu.system.domain.Product;
import com.neuedu.system.mapper.ProductMapper;
import org.junit.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

public class ProductComparisonControllerTest {
    private final AtomicInteger calls = new AtomicInteger();
    private final AtomicInteger reads = new AtomicInteger();
    private boolean priceChanged;
    private final ProductMapper products = (ProductMapper) Proxy.newProxyInstance(ProductMapper.class.getClassLoader(),
            new Class[]{ProductMapper.class}, (proxy, method, args) -> {
                assertEquals("selectPublicProductOffer", method.getName());
                reads.incrementAndGet();
                Long id = (Long) args[0];
                if (id == 9999L) return null;
                Product p = new Product();
                p.setId(id);
                p.setPrice(BigDecimal.valueOf(id + (priceChanged && calls.get() > 0 ? 1 : 0)));
                p.setStock(id == 1 ? 0L : 7L);
                p.setName("商品" + id);
                p.setCreateUser(87654321L);
                return p;
            });
    private final ProductComparisonController controller = new ProductComparisonController(products,
            new GogoAssistantService(new ObjectMapper(), null, null, null, null) {
                @Override public String draft(String task, Object facts, int maxChars) {
                    calls.incrementAndGet();
                    assertFalse(new ObjectMapper().valueToTree(facts).toString().contains("87654321"));
                    return "比较建议";
                }
            });

    private Selection selection(Long... ids) {
        Selection s = new Selection();
        s.setIds(Arrays.asList(ids));
        s.setFocus("主要区别");
        return s;
    }

    @Test
    public void boundsSelectionBeforeAnyQuery() {
        for (Selection s : Arrays.asList(selection(1L), selection(2L, 2L), selection(0L, 2L),
                selection(1L, 2L, 3L, 4L), selection(null, 1L))) {
            assertEquals(500, controller.compare(s).get("code"));
        }
        Selection s = selection(1L, 2L);
        s.setBudget(new BigDecimal("1.123"));
        assertEquals(500, controller.compare(s).get("code"));
        s.setBudget(null);
        s.setFocus("其他指令");
        assertEquals(500, controller.compare(s).get("code"));
        assertEquals(0, reads.get());
    }

    @Test(expected = ServiceException.class)
    public void unlistedProductsAreRejected() {
        controller.compare(selection(1L, 9999L));
    }

    @Test
    public void noRecommendationForUnavailableOrOverBudgetChoices() {
        Selection s = selection(1L, 2L);
        s.setBudget(BigDecimal.ONE);
        Comparison result = (Comparison) controller.compare(s).get("data");
        assertTrue(result.getAdvice().contains("没有"));
        assertEquals(0, calls.get());
        s.setBudget(BigDecimal.valueOf(2));
        result = (Comparison) controller.compare(s).get("data");
        assertEquals(1, calls.get());
        assertEquals("比较建议", result.getAdvice());
        assertEquals(BigDecimal.valueOf(2), result.getOffers().get(1).getPrice());
    }

    @Test
    public void staleAdviceIsDiscarded() {
        priceChanged = true;
        AjaxResult result = controller.compare(selection(2L, 3L));
        assertEquals(500, result.get("code"));
        assertFalse(result.containsKey("data"));
        assertEquals(4, reads.get());
    }
}
