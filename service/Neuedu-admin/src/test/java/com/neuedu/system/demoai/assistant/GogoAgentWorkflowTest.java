package com.neuedu.system.demoai.assistant;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.neuedu.system.demoai.assistant.prompt.GogoPromptFactory;
import com.neuedu.system.demoai.entity.FrequentlyAskedQuestion;
import com.neuedu.system.domain.Product;
import com.neuedu.system.demoai.repository.FAQRepository;
import com.neuedu.system.mapper.ProductMapper;
import com.neuedu.system.service.IOrderInfoService;
import com.sun.net.httpserver.HttpServer;
import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

public class GogoAgentWorkflowTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    public void agentRetrievesKnowledgeThenReadsLiveOfferAndPublishesServerSources() throws Exception {
        List<JsonNode> requests = new ArrayList<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/chat/completions", exchange -> {
            requests.add(mapper.readTree(readAll(exchange.getRequestBody())));
            String event;
            if (requests.size() == 1) {
                event = toolEvent(0, "search_knowledge", "lookup", "{\"query\":\"退款到账时间\"}", "我先核对售后资料。");
            } else if (requests.size() == 2) {
                event = toolEvent(0, "get_product_offer", "offer", "{\"productId\":17}", "")
                        + toolEvent(1, "get_product_offer", "unlisted", "{\"productId\":81}", "");
            } else {
                event = "data: {\"choices\":[{\"delta\":{\"content\":\"到账时间以支付渠道为准【资料2】。当前商品价格为99.90元，库存3件。\"}}]}\n\n";
            }
            byte[] body = (event + "data: [DONE]\n\n").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "text/event-stream");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream output = exchange.getResponseBody()) { output.write(body); }
        });
        server.start();
        AtomicReference<Long> knowledgeScope = new AtomicReference<>();
        FrequentlyAskedQuestion faq = new FrequentlyAskedQuestion();
        faq.setId(81L);
        faq.setQuestion("退款到账时间");
        faq.setAnswer("退款到账时间以支付渠道处理结果为准。");
        faq.setSourceType("PRODUCT");
        FAQRepository faqs = proxy(FAQRepository.class, (instance, method, arguments) -> {
            if ("findForAssistant".equals(method.getName())) {
                knowledgeScope.set((Long) arguments[0]);
                return Collections.singletonList(faq);
            }
            return null;
        });
        AtomicInteger offerReads = new AtomicInteger();
        ProductMapper products = proxy(ProductMapper.class, (instance, method, arguments) -> {
            if ("selectPublicSearchPage".equals(method.getName())) return Collections.emptyList();
            if ("selectPublicProductOffer".equals(method.getName())) {
                assertEquals(17L, arguments[0]);
                offerReads.incrementAndGet();
                return product();
            }
            return null;
        });
        try {
            GogoAssistantService assistant = assistant(faqs, products);
            configure(assistant, server);
            List<List<Map<String, Object>>> sourceEvents = new ArrayList<>();
            List<Map<String, Object>> cards = new ArrayList<>();
            List<ObjectNode> history = new ArrayList<>();
            StringBuilder output = new StringBuilder();
            AtomicReference<Boolean> handoff = new AtomicReference<>();

            assistant.answer("这个怎么处理", 17L, null, history, output::append,
                    sourceEvents::add, cards::add, handoff::set);

            assertEquals(3, requests.size());
            assertEquals(Long.valueOf(17L), knowledgeScope.get());
            assertEquals(2, offerReads.get());
            assertFalse(handoff.get());
            assertTrue(output.toString().contains("库存3件"));
            assertEquals(2, history.size());
            assertTrue(sourceEvents.get(0).stream().noneMatch(source -> Long.valueOf(81L).equals(source.get("sourceId"))));
            assertTrue(sourceEvents.get(sourceEvents.size() - 1).stream()
                    .anyMatch(source -> Long.valueOf(81L).equals(source.get("sourceId"))
                            && !source.containsKey("productId") && Boolean.TRUE.equals(source.get("cited"))));
            assertEquals(1, sourceEvents.get(sourceEvents.size() - 1).stream()
                    .filter(source -> Boolean.TRUE.equals(source.get("cited"))).count());
            JsonNode secondMessages = requests.get(1).path("messages");
            assertEquals("我先核对售后资料。", secondMessages.get(secondMessages.size() - 2).path("content").asText());
            JsonNode knowledgeResult = mapper.readTree(secondMessages.get(secondMessages.size() - 1).path("content").asText());
            assertEquals("found", knowledgeResult.path("status").asText());
            assertTrue(knowledgeResult.path("sources").toString().contains("退款到账时间"));
            assertEquals(2, knowledgeResult.path("sources").get(0).path("citationNumber").asInt());
            JsonNode finalMessages = requests.get(2).path("messages");
            assertEquals("unlisted", finalMessages.get(finalMessages.size() - 1).path("tool_call_id").asText());
            assertTrue(finalMessages.get(finalMessages.size() - 1).path("content").asText().contains("请先搜索"));
            assertTrue(requests.get(0).path("tools").toString().contains("search_knowledge"));
            assertTrue(requests.get(0).path("tools").toString().contains("get_product_offer"));
            assertFalse(requests.get(0).path("tools").toString().contains("get_my_order_status"));
            assertEquals("deepseek-v4-pro-202606", requests.get(0).path("model").asText());
            assertFalse(requests.get(0).has("thinking"));
            Map<String, Object> card = cards.get(cards.size() - 1);
            assertEquals("get_product_offer", card.get("tool"));
            assertTrue(card.get("items").toString().contains("99.90"));
            assertEquals(2D / 3D, (Double) assistant.metricsSnapshot().get("toolSuccessRate"), 0D);
        } finally {
            server.stop(0);
        }
    }

    @Test
    public void toolsRejectScopeOverridesAndMalformedProductIdsBeforeReadingData() throws Exception {
        AtomicInteger reads = new AtomicInteger();
        InvocationHandler rejectQueries = (instance, method, arguments) -> {
            reads.incrementAndGet();
            return null;
        };
        GogoAssistantService assistant = assistant(proxy(FAQRepository.class, rejectQueries), proxy(ProductMapper.class, rejectQueries));
        String[] invalidKnowledge = {
                "{\"query\":\"退款\",\"productId\":999}", "{\"query\":7}", "{\"query\":\" \"}",
                "{\"query\":\"" + String.join("", Collections.nCopies(201, "问")) + "\"}"
        };
        for (String input : invalidKnowledge) {
            assertFalse(assistant.executeToolResult("search_knowledge", mapper.readTree(input), null).success);
        }
        String[] invalidProducts = {
                "{}", "{\"productId\":0}", "{\"productId\":-1}", "{\"productId\":\"17\"}", "{\"productId\":1.1}",
                "{\"productId\":9223372036854775808}", "{\"productId\":17,\"userId\":2}", "{\"productId\":17}"
        };
        for (String input : invalidProducts) {
            assertFalse(assistant.executeToolResult("get_product_offer", mapper.readTree(input), null).success);
        }
        assertFalse(assistant.executeToolResult("refund_order", mapper.readTree("{}"), null).success);
        assertEquals(0, reads.get());
    }

    @Test
    public void missingKnowledgeHasAnExplicitNoMatchResult() throws Exception {
        GogoAssistantService assistant = assistant(
                proxy(FAQRepository.class, (instance, method, arguments) -> Collections.emptyList()),
                proxy(ProductMapper.class, (instance, method, arguments) ->
                        "selectPublicSearchPage".equals(method.getName()) ? Collections.emptyList() : null));

        GogoAssistantService.ToolResult knowledge = assistant.executeToolResult("search_knowledge", mapper.readTree("{\"query\":\"未知资料\"}"), null);
        assertEquals("no_match", mapper.readTree(knowledge.content).path("status").asText());
        assertTrue(mapper.readTree(knowledge.content).path("sources").isEmpty());
    }

    private GogoAssistantService assistant(FAQRepository faqs, ProductMapper products) {
        IOrderInfoService orders = proxy(IOrderInfoService.class, (instance, method, arguments) -> {
            throw new AssertionError("This workflow must not read orders");
        });
        return new GogoAssistantService(mapper, faqs, products, orders, new GogoPromptFactory());
    }

    private void configure(GogoAssistantService assistant, HttpServer server) throws Exception {
        set(assistant, "apiKey", "unit-test-key");
        set(assistant, "baseUrl", "http://127.0.0.1:" + server.getAddress().getPort());
        set(assistant, "model", "deepseek-v4-pro-202606");
        set(assistant, "readTimeout", 2000);
    }

    private Product product() {
        Product product = new Product();
        product.setId(17L);
        product.setName("轻便耳机");
        product.setPrice(new BigDecimal("99.90"));
        product.setStock(3L);
        return product;
    }

    private String toolEvent(int index, String name, String id, String arguments, String text) throws java.io.IOException {
        ObjectNode event = mapper.createObjectNode();
        ObjectNode delta = event.putArray("choices").addObject().putObject("delta");
        delta.put("content", text);
        ObjectNode call = delta.putArray("tool_calls").addObject();
        call.put("index", index); call.put("id", id); call.put("type", "function");
        call.putObject("function").put("name", name).put("arguments", arguments);
        return "data: " + mapper.writeValueAsString(event) + "\n\n";
    }

    private byte[] readAll(InputStream input) throws java.io.IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] bytes = new byte[1024];
        int count;
        while ((count = input.read(bytes)) != -1) buffer.write(bytes, 0, count);
        return buffer.toByteArray();
    }

    private void set(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    @SuppressWarnings("unchecked")
    private <T> T proxy(Class<T> type, InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler);
    }
}
