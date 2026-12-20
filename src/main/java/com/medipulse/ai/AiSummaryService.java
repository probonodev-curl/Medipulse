package com.medipulse.ai;

import com.medipulse.dto.KafkaEvents.EvaluatedItem;
import com.medipulse.model.ResultFlag;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * Generates plain-language lab summaries via LLM Gateway or Ollama, protected by a
 * Resilience4j CircuitBreaker. Never sends personal identifiers and always appends a safety disclaimer.
 */
@Service
public class AiSummaryService {

    private static final Logger log = LoggerFactory.getLogger(AiSummaryService.class);
    public static final String PROMPT_VERSION = "v1.0";
    public static final String DISCLAIMER =
        "Note: This explanation is for informational clarity only and is not a medical diagnosis. Please consult a qualified doctor.";

    private final String provider;
    private final String gatewayUrl;
    private final String gatewayApiKey;
    private final String ollamaUrl;
    private final String model;
    private final RestClient restClient;
    private final CircuitBreaker circuitBreaker;

    public AiSummaryService(
        @Value("${medipulse.ai.provider:mock}") String provider,
        @Value("${medipulse.ai.gateway-url:http://127.0.0.1:8000}") String gatewayUrl,
        @Value("${medipulse.ai.gateway-api-key:}") String gatewayApiKey,
        @Value("${medipulse.ai.ollama-url:http://127.0.0.1:11434}") String ollamaUrl,
        @Value("${medipulse.ai.model:llama3.2:3b}") String model,
        @Value("${medipulse.ai.timeout-ms:8000}") int timeoutMs
    ) {
        this.provider = provider;
        this.gatewayUrl = gatewayUrl;
        this.gatewayApiKey = gatewayApiKey;
        this.ollamaUrl = ollamaUrl;
        this.model = model;

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(timeoutMs));
        factory.setReadTimeout(Duration.ofMillis(timeoutMs));
        this.restClient = RestClient.builder().requestFactory(factory).build();

        CircuitBreakerConfig cbConfig = CircuitBreakerConfig.custom()
            .slidingWindowSize(4)
            .minimumNumberOfCalls(2)
            .failureRateThreshold(50.0f)
            .waitDurationInOpenState(Duration.ofSeconds(30))
            .build();
        this.circuitBreaker = CircuitBreaker.of("aiSummary", cbConfig);
    }

    public SummaryOutcome generateSummary(String testType, ResultFlag overallFlag, List<EvaluatedItem> items) {
        if ("mock".equalsIgnoreCase(provider)) {
            return SummaryOutcome.success(buildDeterministicSummary(testType, overallFlag, items), "local-template");
        }

        String prompt = buildPrompt(testType, items);
        try {
            String raw = circuitBreaker.executeSupplier(() -> callProvider(prompt));
            String cleaned = sanitizeAndAppendDisclaimer(raw);
            return SummaryOutcome.success(cleaned, model);
        } catch (Exception ex) {
            log.warn("AI summary provider '{}' unavailable (circuit state={}): {}",
                provider, circuitBreaker.getState(), ex.getMessage());
            return SummaryOutcome.pending("AI summary is temporarily queued while the language model recovers. " + DISCLAIMER);
        }
    }

    public CircuitBreaker.State getCircuitState() {
        return circuitBreaker.getState();
    }

    String buildPrompt(String testType, List<EvaluatedItem> items) {
        String lines = items.stream()
            .map(i -> "- %s: %s %s (%s)".formatted(i.parameterName(), i.value(), i.unit(), i.flag()))
            .collect(Collectors.joining("\n"));
        return """
            You are explaining synthetic diagnostic lab results to a patient in plain, calm language.
            Rules:
            1. Explain abnormal or critical values simply; do NOT diagnose any disease.
            2. Do NOT prescribe or recommend treatments or medications.
            3. Keep the explanation under 120 words.
            Test Type: %s
            Parameters:
            %s
            """.formatted(testType, lines);
    }

    @SuppressWarnings("unchecked")
    private String callProvider(String prompt) {
        if ("gateway".equalsIgnoreCase(provider)) {
            Map<String, Object> body = Map.of(
                "model", model,
                "temperature", 0.0,
                "max_tokens", 250,
                "messages", List.of(Map.of("role", "user", "content", prompt))
            );
            Map<String, Object> response = restClient.post()
                .uri(gatewayUrl + "/v1/chat")
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-API-Key", gatewayApiKey)
                .body(body)
                .retrieve()
                .body(Map.class);
            if (response == null || response.get("text") == null) {
                throw new IllegalStateException("Empty response from LLM Gateway");
            }
            return String.valueOf(response.get("text"));
        }

        if ("ollama".equalsIgnoreCase(provider)) {
            Map<String, Object> body = Map.of(
                "model", model,
                "stream", false,
                "messages", List.of(Map.of("role", "user", "content", prompt))
            );
            Map<String, Object> response = restClient.post()
                .uri(ollamaUrl + "/api/chat")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(Map.class);
            if (response == null || !(response.get("message") instanceof Map<?, ?> msg) || msg.get("content") == null) {
                throw new IllegalStateException("Empty response from Ollama");
            }
            return String.valueOf(msg.get("content"));
        }

        throw new IllegalArgumentException("Unsupported AI provider: " + provider);
    }

    private String sanitizeAndAppendDisclaimer(String raw) {
        String text = raw == null ? "" : raw.trim();
        if (text.length() > 1500) {
            text = text.substring(0, 1500) + "...";
        }
        if (!text.contains("not a medical diagnosis")) {
            text = text + "\n\n" + DISCLAIMER;
        }
        return text;
    }

    private String buildDeterministicSummary(String testType, ResultFlag overallFlag, List<EvaluatedItem> items) {
        List<EvaluatedItem> abnormal = items.stream()
            .filter(i -> i.flag() != ResultFlag.NORMAL)
            .toList();
        if (abnormal.isEmpty()) {
            return "Your %s values are all within standard reference ranges (%s). %s"
                .formatted(testType, overallFlag, DISCLAIMER);
        }
        String details = abnormal.stream()
            .map(i -> "%s is %s (%s %s)".formatted(i.parameterName(), i.flag().name().toLowerCase(), i.value(), i.unit()))
            .collect(Collectors.joining("; "));
        String urgency = overallFlag == ResultFlag.CRITICAL
            ? "One or more values are in the critical range and require prompt review by a clinician. "
            : "Some values fall outside the typical range. ";
        return "For your %s panel: %s. %s%s".formatted(testType, details, urgency, DISCLAIMER);
    }

    public record SummaryOutcome(boolean available, String text, String modelUsed) {
        public static SummaryOutcome success(String text, String modelUsed) {
            return new SummaryOutcome(true, text, modelUsed);
        }

        public static SummaryOutcome pending(String fallbackText) {
            return new SummaryOutcome(false, fallbackText, null);
        }
    }
}
