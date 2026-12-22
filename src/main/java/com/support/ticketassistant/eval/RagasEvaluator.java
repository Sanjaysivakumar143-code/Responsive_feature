package com.support.ticketassistant.eval;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.support.ticketassistant.domain.Ticket;
import com.support.ticketassistant.llm.OpenAiChatResponse;
import org.springframework.core.env.Environment;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/**
 * RAGAS-style evaluation of one analyzed ticket, using the configured LLM as the judge.
 *
 * faithfulness    (0-1): share of statements in the summary that are supported by the ticket.
 * answerRelevancy (0-1): how well the suggested response addresses the customer's issue.
 */
@Component
public class RagasEvaluator {

    public record Result(Integer ticketId, Double faithfulness, Double answerRelevancy,
                         List<String> unsupportedStatements, String relevancyReason) {}

    record Statements(List<String> statements) {}
    record Verdict(String statement, int verdict) {}
    record Verdicts(List<Verdict> verdicts) {}
    record Relevancy(double score, String reason) {}

    private static final String STATEMENTS_PROMPT = """
            Break the following text into short, standalone factual statements. Do not use pronouns.
            Respond with JSON only: {"statements": ["...", "..."]}

            Text: %s
            """;

    private static final String VERDICTS_PROMPT = """
            For each statement, return verdict 1 if it can be directly inferred from the context, otherwise 0.
            Respond with JSON only: {"verdicts": [{"statement": "...", "verdict": 1}]}

            Context: %s

            Statements: %s
            """;

    private static final String RELEVANCY_PROMPT = """
            Rate how well the support response addresses the customer's specific issue in the ticket.
            Score from 0.0 (irrelevant or generic) to 1.0 (directly addresses the issue). Use 0.0 for evasive or noncommittal replies.
            Respond with JSON only: {"score": 0.0, "reason": "..."}

            Ticket: %s

            Response: %s
            """;

    private final ObjectMapper objectMapper;
    private final boolean available;
    private final String model;
    private final RestClient restClient;

    public RagasEvaluator(Environment env, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper.copy().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        String provider = env.getProperty("llm.provider", "mock");
        this.available = !"mock".equalsIgnoreCase(provider);
        this.model = env.getProperty("llm." + provider + ".model");

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(30000);
        factory.setReadTimeout(30000);
        this.restClient = RestClient.builder()
                .baseUrl(env.getProperty("llm." + provider + ".base-url", "http://localhost"))
                .defaultHeader("Authorization", "Bearer " + env.getProperty("llm." + provider + ".api-key", ""))
                .requestFactory(factory)
                .build();
    }

    public boolean isAvailable() { return available; }

    public Result evaluate(Ticket ticket) {
        String ticketText = "Subject: " + ticket.getSubject() + "\nDescription: " + ticket.getDescription();
        String summary = ticket.getAnalysis().getSummary();
        String response = ticket.getAnalysis().getSuggestedResponse();

        // Faithfulness: summary -> statements -> check each against the ticket.
        List<String> statements = ask(STATEMENTS_PROMPT.formatted(summary), Statements.class).statements();
        Double faithfulness = null;
        List<String> unsupported = List.of();
        if (statements != null && !statements.isEmpty()) {
            List<Verdict> verdicts = ask(VERDICTS_PROMPT.formatted(ticketText, toJson(statements)), Verdicts.class).verdicts();
            if (verdicts != null && !verdicts.isEmpty()) {
                long supported = verdicts.stream().filter(v -> v.verdict() == 1).count();
                faithfulness = (double) supported / verdicts.size();
                unsupported = verdicts.stream().filter(v -> v.verdict() != 1).map(Verdict::statement).toList();
            }
        }

        // Answer relevancy: does the suggested response address the ticket?
        Relevancy relevancy = ask(RELEVANCY_PROMPT.formatted(ticketText, response), Relevancy.class);
        double relevancyScore = Math.max(0.0, Math.min(1.0, relevancy.score()));

        return new Result(ticket.getId(), faithfulness, relevancyScore, unsupported, relevancy.reason());
    }

    private <T> T ask(String prompt, Class<T> type) {
        OpenAiChatResponse reply = restClient.post()
                .uri("/chat/completions")
                .body(Map.of("model", model, "temperature", 0.0,
                        "messages", List.of(Map.of("role", "user", "content", prompt))))
                .retrieve()
                .body(OpenAiChatResponse.class);
        if (reply == null || reply.choices() == null || reply.choices().isEmpty()) {
            throw new IllegalStateException("Judge LLM returned no answer");
        }
        String raw = reply.choices().get(0).message().content();
        int start = raw.indexOf('{');
        int end = raw.lastIndexOf('}');
        try {
            return objectMapper.readValue(start >= 0 && end > start ? raw.substring(start, end + 1) : raw, type);
        } catch (Exception e) {
            throw new IllegalStateException("Judge LLM returned invalid JSON: " + e.getMessage(), e);
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}