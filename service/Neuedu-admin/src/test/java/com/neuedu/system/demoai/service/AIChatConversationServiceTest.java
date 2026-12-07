package com.neuedu.system.demoai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.neuedu.system.demoai.entity.AIChatConversation;
import com.neuedu.system.demoai.entity.AIChatMessage;
import com.neuedu.system.demoai.repository.AIChatConversationRepository;
import com.neuedu.system.demoai.repository.AIChatMessageRepository;
import org.junit.Test;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AIChatConversationServiceTest {
    @Test
    public void createsANewOpaqueConversationWhenRequestedKeyIsNotOwned() {
        AIChatConversationRepository conversations = proxy(AIChatConversationRepository.class, (instance, method, args) -> {
            if ("findByConversationKeyAndUserId".equals(method.getName())) return Optional.empty();
            if ("saveAndFlush".equals(method.getName())) {
                AIChatConversation conversation = (AIChatConversation) args[0];
                conversation.setId(7L);
                return conversation;
            }
            return defaultValue(method.getReturnType());
        });
        AIChatConversationService service = new AIChatConversationService(conversations, proxy(AIChatMessageRepository.class,
                (instance, method, args) -> defaultValue(method.getReturnType())), new ObjectMapper());

        AIChatConversationService.Opened opened = service.open("7f4e8888-8d6e-40d9-a6e6-cb9ebf295615", 99L);

        assertNotEquals("7f4e8888-8d6e-40d9-a6e6-cb9ebf295615", opened.getKey());
        assertEquals(Long.valueOf(7L), opened.getId());
        assertEquals(0, opened.getHistory().size());
    }

    @Test
    public void restoresRecentHistoryInChronologicalOrder() {
        List<AIChatMessage> newestFirst = new ArrayList<>();
        for (int id = 12; id >= 1; id--) {
            AIChatMessage message = new AIChatMessage();
            message.setId((long) id);
            message.setRole(id % 2 == 0 ? "assistant" : "user");
            message.setContent("message-" + id);
            newestFirst.add(message);
        }
        AIChatMessageRepository messages = proxy(AIChatMessageRepository.class, (instance, method, args) -> {
            if ("findByConversationIdOrderByIdDesc".equals(method.getName())) return newestFirst;
            return defaultValue(method.getReturnType());
        });
        AIChatConversationService service = new AIChatConversationService(proxy(AIChatConversationRepository.class,
                (instance, method, args) -> defaultValue(method.getReturnType())), messages, new ObjectMapper());

        List<com.fasterxml.jackson.databind.node.ObjectNode> history = service.load(23L);

        assertEquals(12, history.size());
        assertEquals("message-1", history.get(0).path("content").asText());
        assertEquals("message-12", history.get(11).path("content").asText());
    }

    @Test
    public void refusesToSaveMessagesForAConversationNotOwnedByTheUser() {
        AIChatConversationRepository conversations = proxy(AIChatConversationRepository.class,
                (instance, method, args) -> "findByConversationKeyAndUserId".equals(method.getName()) ? Optional.empty() : defaultValue(method.getReturnType()));
        AIChatConversationService service = new AIChatConversationService(conversations,
                proxy(AIChatMessageRepository.class, (instance, method, args) -> defaultValue(method.getReturnType())), new ObjectMapper());

        assertFalse(service.saveExchange("7f4e8888-8d6e-40d9-a6e6-cb9ebf295615", 55L, "question", "answer"));
    }

    @Test
    public void clearsOnlyTheAuthenticatedUsersConversation() {
        AIChatConversation conversation = new AIChatConversation(); conversation.setId(31L);
        AIChatConversationRepository conversations = proxy(AIChatConversationRepository.class, (instance, method, args) -> {
            if ("findByConversationKeyAndUserId".equals(method.getName())) {
                assertEquals("7f4e8888-8d6e-40d9-a6e6-cb9ebf295615", args[0]);
                assertEquals(Long.valueOf(55L), args[1]);
                return Optional.of(conversation);
            }
            return defaultValue(method.getReturnType());
        });
        AIChatMessageRepository messages = proxy(AIChatMessageRepository.class,
                (instance, method, args) -> "deleteByConversationId".equals(method.getName()) ? null : defaultValue(method.getReturnType()));
        AIChatConversationService service = new AIChatConversationService(conversations, messages, new ObjectMapper());

        assertTrue(service.clear("7f4e8888-8d6e-40d9-a6e6-cb9ebf295615", 55L));
    }

    @Test
    public void savesAndRestoresStructuredRepliesAlongsidePlainTextHistory() {
        AIChatConversation conversation = new AIChatConversation(); conversation.setId(31L);
        AIChatConversationRepository conversations = proxy(AIChatConversationRepository.class,
                (instance, method, args) -> "findByConversationKeyAndUserId".equals(method.getName())
                    ? Optional.of(conversation) : defaultValue(method.getReturnType()));
        List<AIChatMessage> saved = new ArrayList<>();
        AIChatMessageRepository messages = proxy(AIChatMessageRepository.class, (instance, method, args) -> {
            if ("save".equals(method.getName())) saved.add(0, (AIChatMessage) args[0]);
            if ("findByConversationIdOrderByIdDesc".equals(method.getName())) return new ArrayList<>(saved);
            return defaultValue(method.getReturnType());
        });
        ObjectMapper mapper = new ObjectMapper();
        AIChatConversationService service = new AIChatConversationService(conversations, messages, mapper);
        String key = "7f4e8888-8d6e-40d9-a6e6-cb9ebf295615";
        assertTrue(service.saveExchange(key, 55L, "以前的问题", "旧回复"));
        ObjectNode details = mapper.createObjectNode().put("handoff", true);
        details.putArray("sources").addObject().put("title", "配送说明");
        details.putArray("toolResults").addObject().put("tool", "search_products");
        assertTrue(service.saveExchange(key, 55L, "新问题", "带资料的回复", details));

        List<ObjectNode> history = service.load(31L);
        assertEquals("旧回复", history.get(1).path("content").asText());
        assertEquals("带资料的回复", history.get(3).path("content").asText());
        assertEquals("配送说明", history.get(3).at("/sources/0/title").asText());
        assertEquals("search_products", history.get(3).at("/toolResults/0/tool").asText());
        assertTrue(history.get(3).path("handoff").asBoolean());
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler);
    }

    private static Object defaultValue(Class<?> type) {
        if (Optional.class.isAssignableFrom(type)) return Optional.empty();
        if (!type.isPrimitive()) return null;
        if (type == boolean.class) return false;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        return null;
    }
}
