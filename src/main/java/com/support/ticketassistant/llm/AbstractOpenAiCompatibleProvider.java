package com.support.ticketassistant.llm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.support.ticketassistant.exception.LlmTimeoutException;
import com.support.ticketassistant.exception.LlmValidationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public abstract class AbstractOpenAiCompatibleProvider implements LlmProvider {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String model;
    private final boolean jsonMode;
    private final String promptTemplate;

    @Value("${llm.temperature:0.0}")
    private double temperature;

    protected AbstractOpenAiCompatibleProvider(String baseUrl, String apiKey, String model,
                                               long timeoutMs, boolean jsonMode, ObjectMapper objectMapper) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout((int) timeoutMs);
        requestFactory.setReadTimeout((int) timeoutMs);

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .requestFactory(requestFactory)
                .build();
        this.model = model;
        this.jsonMode = jsonMode;
        this.objectMapper = objectMapper;
        this.promptTemplate = loadPromptTemplate();
    }

    private String loadPromptTemplate() {
        try (InputStream in = getClass().getResourceAsStream("/prompts/ticket-analysis-prompt.txt")) {
            if (in == null) throw new IllegalStateException("Prompt template not found on classpath");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Unable to load prompt template", e);
        }
    }

    @Override
    @Retryable(retryFor = LlmTimeoutException.class, maxAttempts = 3, backoff = @Backoff(delay = 500, multiplier = 2))
    public LlmAnalysisResult analyze(LlmAnalysisRequest request) {
        String prompt = promptTemplate
                .replace("{{subject}}", safe(request.subject()))
                .replace("{{priority}}", String.valueOf(request.priority()))
                .replace("{{product}}", safe(request.product()))
                .replace("{{description}}", safe(request.description()));

        Map<String, Object> body = new HashMap<>();
        body.put("model", model);
        body.put("temperature", temperature);
        body.put("messages", List.of(Map.of("role", "user", "content", prompt)));
        if (jsonMode) {
            body.put("response_format", Map.of("type", "json_object"));
        }

        String rawJson;
        try {
            OpenAiChatResponse response = restClient.post()
                    .uri("/chat/completions")
                    .body(body)
                    .retrieve()
                    .body(OpenAiChatResponse.class);

            if (response == null || response.choices() == null || response.choices().isEmpty()) {
                throw new LlmValidationException("LLM provider returned no choices");
            }
            rawJson = response.choices().get(0).message().content();
        } catch (ResourceAccessException e) {
            throw new LlmTimeoutException("Timed out calling LLM provider", e);
        } catch (RestClientResponseException e) {
            throw new LlmValidationException("LLM provider returned an error: " + e.getStatusCode());
        }

        try {
            return objectMapper.readValue(extractJson(rawJson), LlmAnalysisResult.class);
        } catch (Exception e) {
            throw new LlmValidationException("LLM response was not valid JSON: " + e.getMessage());
        }
    }

    private String extractJson(String raw) {
        if (raw == null) return "";
        int start = raw.indexOf('{');
        int end = raw.lastIndexOf('}');
        return (start >= 0 && end > start) ? raw.substring(start, end + 1) : raw;
    }

    private String safe(String value) { return value == null ? "" : value; }
}
