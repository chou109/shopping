package com.neuedu.system.demoai.assistant;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.neuedu.system.demoai.assistant.prompt.GogoPromptFactory;
import com.neuedu.system.demoai.entity.FrequentlyAskedQuestion;
import com.neuedu.system.demoai.repository.FAQRepository;
import com.neuedu.system.mapper.ProductMapper;
import com.neuedu.system.service.IOrderInfoService;
import org.junit.Assume;
import org.junit.Test;

import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.assertTrue;

/** Small deterministic smoke evaluation; results are not a substitute for a labeled production corpus. */
public class GogoRetrievalEvaluationTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    public void fixedQueriesMeetRecallMrrAndNoAnswerThresholds() throws Exception {
        JsonNode fixture = loadFixture();
        Scores scores = evaluate(buildAssistant(fixture, null), fixture.path("cases"), false, false);
        assertTrue("synthetic Recall@5=" + scores.recall(), scores.recall() >= 0.75D);
        assertTrue("synthetic MRR=" + scores.mrr(), scores.mrr() >= 0.6D);
        assertTrue("synthetic no-answer accuracy=" + scores.noAnswer(), scores.noAnswer() == 1D);
    }

    @Test
    public void compareBm25AndConfiguredEmbeddingModel() throws Exception {
        String url = System.getProperty("gogo.eval.embedding-url", "");
        Assume.assumeTrue(!url.isEmpty());
        JsonNode fixture = loadFixture();
        OpenAiCompatibleEmbeddingProvider provider = new OpenAiCompatibleEmbeddingProvider(mapper);
        setField(provider, "baseUrl", url);
        setField(provider, "model", System.getProperty("gogo.eval.embedding-model", ""));
        setField(provider, "apiKey", System.getenv("AI_EMBEDDING_API_KEY"));
        setField(provider, "connectTimeout", 3000);
        setField(provider, "readTimeout", 30000);
        assertTrue("Embedding must be configured", provider.isConfigured());
        assertTrue("Embedding probe must return a vector", provider.embed(Collections.singletonList("客服资料")).get(0).length > 0);

        GogoAssistantService lexical = buildAssistant(fixture, null);
        GogoAssistantService hybrid = buildAssistant(fixture, provider);
        setField(hybrid, "embeddingQueryPrefix", System.getProperty("gogo.eval.query-prefix", ""));
        setField(hybrid, "minimumEmbeddingSimilarity", Double.parseDouble(System.getProperty("gogo.eval.threshold", "0.52")));
        JsonNode cases = fixture.path("comparisonCases");
        System.out.println("BM25   " + evaluate(lexical, cases, false, true));
        System.out.println("Hybrid " + evaluate(hybrid, cases, false, true));
        if (Boolean.getBoolean("gogo.eval.live-chat")) {
            configureChat(lexical);
            configureChat(hybrid);
            System.out.println("BM25 chat   " + evaluate(lexical, cases, true, true));
            System.out.println("Hybrid chat " + evaluate(hybrid, cases, true, true));
        }
    }

    private void configureChat(GogoAssistantService assistant) throws Exception {
        Properties config = new Properties();
        try (InputStream input = Files.newInputStream(Paths.get(System.getProperty("user.home"), ".config/shopping/gogo.properties"))) {
            config.load(input);
        }
        String key = config.getProperty("ai.gogo.api-key", "");
        assertTrue("Chat API key must be configured", !key.trim().isEmpty());
        setField(assistant, "apiKey", key);
        setField(assistant, "baseUrl", config.getProperty("ai.gogo.base-url"));
        setField(assistant, "model", config.getProperty("ai.gogo.model"));
        setField(assistant, "connectTimeout", 5000);
        setField(assistant, "readTimeout", 45000);
        setField(assistant, "disableThinking", Boolean.parseBoolean(config.getProperty("ai.gogo.disable-thinking", "false")));
    }

    private JsonNode loadFixture() throws Exception {
        try (InputStream input = getClass().getResourceAsStream("/gogo-rag-evaluation.json")) {
            if (input == null) throw new IllegalStateException("missing_gogo_rag_evaluation_fixture");
            return mapper.readTree(input);
        }
    }

    private GogoAssistantService buildAssistant(JsonNode fixture, EmbeddingProvider provider) {
        List<FrequentlyAskedQuestion> corpus = new ArrayList<>();
        for (JsonNode item : fixture.path("corpus")) {
            FrequentlyAskedQuestion faq = new FrequentlyAskedQuestion();
            faq.setId(item.path("id").asLong());
            faq.setQuestion(item.path("question").asText());
            faq.setAnswer(item.path("answer").asText());
            faq.setSourceType("FAQ");
            corpus.add(faq);
        }
        FAQRepository faqs = proxy(FAQRepository.class, (proxy, method, args) ->
                "findForAssistant".equals(method.getName()) ? corpus : defaultValue(method.getReturnType()));
        ProductMapper products = proxy(ProductMapper.class, (proxy, method, args) ->
                "selectPublicSearchPage".equals(method.getName()) ? Collections.emptyList() : defaultValue(method.getReturnType()));
        return new GogoAssistantService(mapper, faqs, products,
                proxy(IOrderInfoService.class, (proxy, method, args) -> defaultValue(method.getReturnType())),
                new GogoPromptFactory(), provider);
    }

    private Scores evaluate(GogoAssistantService assistant, JsonNode cases, boolean liveChat, boolean report) {
        Scores scores = new Scores();
        int caseNumber = 0;
        for (JsonNode testCase : cases) {
            caseNumber++;
            JsonNode expectedNode = testCase.get("expectedSourceId");
            Long expected = expectedNode.isNull() ? null : expectedNode.asLong();
            AtomicReference<List<Map<String, Object>>> result = new AtomicReference<>(Collections.emptyList());
            AtomicReference<List<Map<String, Object>>> initial = new AtomicReference<>();
            AtomicBoolean handoff = new AtomicBoolean();
            AtomicBoolean modelFailed = new AtomicBoolean();
            StringBuilder answer = new StringBuilder();
            assistant.answer(testCase.path("query").asText(), null, null, new ArrayList<>(), answer::append,
                    sources -> { initial.compareAndSet(null, sources); result.set(sources); },
                    tool -> { }, handoff::set, () -> modelFailed.set(true));
            if (liveChat) assertTrue("Chat request failed for case " + caseNumber, !modelFailed.get());
            List<Object> rankedIds = new ArrayList<>();
            for (Map<String, Object> item : initial.get()) rankedIds.add(item.get("sourceId"));
            List<Object> citedIds = new ArrayList<>();
            for (Map<String, Object> item : result.get()) {
                if (liveChat && Boolean.TRUE.equals(item.get("cited"))) citedIds.add(item.get("sourceId"));
            }
            if (expected == null) {
                scores.negative++;
                if (rankedIds.isEmpty()) scores.noCandidates++;
                if (liveChat && handoff.get() && citedIds.isEmpty()) scores.abstained++;
            } else {
                scores.positive++;
                int rank = rankedIds.indexOf(expected) + 1;
                if (rank > 0) {
                    scores.recalled++;
                    scores.reciprocalRanks += 1D / rank;
                }
                if (citedIds.contains(expected)) scores.answersWithExpectedCitation++;
            }
            scores.candidates += rankedIds.size();
            if (rankedIds.contains(expected)) scores.relevantCandidates++;
            scores.citations += citedIds.size();
            if (citedIds.contains(expected)) scores.correctCitations++;
            if (report) System.out.printf("case=%02d expected=%s retrieved=%s cited=%s handoff=%s%n",
                    caseNumber, expected, rankedIds, citedIds, handoff.get());
            if (liveChat && Boolean.getBoolean("gogo.eval.show-answers")) {
                System.out.println("sample-answer " + caseNumber + " " + answer.toString().replace('\n', ' '));
            }
        }
        return scores;
    }

    private static class Scores {
        int positive, negative, recalled, noCandidates, candidates, relevantCandidates;
        int citations, correctCitations, answersWithExpectedCitation, abstained;
        double reciprocalRanks;

        double recall() { return (double) recalled / positive; }
        double mrr() { return reciprocalRanks / positive; }
        double noAnswer() { return (double) noCandidates / negative; }

        @Override
        public String toString() {
            return String.format(Locale.ROOT, "Recall@5=%.3f MRR=%.3f relevantCandidates=%d/%d "
                            + "noCandidates=%d/%d correctCitations=%d/%d answerCitationCoverage=%d/%d noAnswerHandoffs=%d/%d",
                    recall(), mrr(), relevantCandidates, candidates, noCandidates, negative,
                    correctCitations, citations, answersWithExpectedCitation, positive, abstained, negative);
        }
    }

    private void setField(Object object, String name, Object value) throws Exception {
        java.lang.reflect.Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(object, value);
    }

    @SuppressWarnings("unchecked")
    private <T> T proxy(Class<T> type, java.lang.reflect.InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler);
    }

    private Object defaultValue(Class<?> type) {
        if (!type.isPrimitive()) return null;
        if (type == boolean.class) return false;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        if (type == double.class) return 0D;
        return null;
    }
}
