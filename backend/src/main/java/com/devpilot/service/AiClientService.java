package com.devpilot.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Flux;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class AiClientService {

    private final WebClient webClient;
    private final ObjectMapper objectMapper;
    private final String baseUrl;
    private final String apiKey;
    private final String chatModel;
    private final String embeddingModel;
    private final int embeddingDimensions;

    public AiClientService(
            WebClient.Builder builder,
            ObjectMapper objectMapper,
            @Value("${devpilot.ai.base-url}") String baseUrl,
            @Value("${devpilot.ai.api-key}") String apiKey,
            @Value("${devpilot.ai.chat-model}") String chatModel,
            @Value("${devpilot.ai.embedding-model}") String embeddingModel,
            @Value("${devpilot.ai.embedding-dimensions:768}") int embeddingDimensions
    ) {
        String normalizedBaseUrl = baseUrl == null ? "" : baseUrl.trim().replaceAll("/+$", "");
        this.webClient = builder
                .baseUrl(normalizedBaseUrl)
                .codecs(c -> c.defaultCodecs().maxInMemorySize(16 * 1024 * 1024))
                .build();
        this.objectMapper = objectMapper;
        this.baseUrl = normalizedBaseUrl;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.chatModel = chatModel == null ? "" : chatModel.trim();
        this.embeddingModel = embeddingModel == null ? "" : embeddingModel.trim();
        this.embeddingDimensions = embeddingDimensions;
    }

    public boolean isConfigured() {
        return !apiKey.isBlank();
    }

    public float[] createEmbedding(String input) {
        if (!isConfigured()) {
            throw new IllegalStateException("AI_API_KEY is not configured");
        }
        String sanitizedInput = input == null ? "" : input.trim();
        if (sanitizedInput.isEmpty()) {
            throw new IllegalArgumentException("Embedding input cannot be empty");
        }

        Map<String, Object> body = new HashMap<>();
        body.put("model", embeddingModel);
        body.put("input", sanitizedInput);
        if (embeddingDimensions > 0 && !baseUrl.contains("ollama")) {
            body.put("dimensions", embeddingDimensions);
        }

        JsonNode response;
        try {
            response = webClient.post()
                    .uri("/embeddings")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(JsonNode.class)
                    .block();
        } catch (WebClientResponseException ex) {
            throw new IllegalStateException(
                    "AI embedding error (" + ex.getStatusCode().value() + "): " + ex.getResponseBodyAsString(), ex
            );
        }

        if (response == null || response.path("data").isEmpty()) {
            throw new IllegalStateException("Embedding response did not contain data");
        }
        JsonNode vectorNode = response.path("data").get(0).path("embedding");
        float[] vector = new float[vectorNode.size()];
        for (int i = 0; i < vectorNode.size(); i++) {
            vector[i] = (float) vectorNode.get(i).asDouble();
        }
        return vector;
    }

    public Flux<String> streamChatCompletion(String systemPrompt, String userPrompt) {
        if (!isConfigured()) {
            return Flux.just("AI_API_KEY is not configured. Set it in .env to enable live RAG responses.");
        }

        Map<String, Object> body = Map.of(
                "model", chatModel,
                "stream", true,
                "temperature", 0.2,
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)
                )
        );

        return webClient.post()
                .uri("/chat/completions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .bodyValue(body)
                .retrieve()
                .bodyToFlux(String.class)
                .onErrorMap(WebClientResponseException.class, ex -> new IllegalStateException(
                        "AI chat error (" + ex.getStatusCode().value() + "): " + ex.getResponseBodyAsString(), ex
                ))
                .flatMap(this::extractDeltaTokens);
    }

    public String completeChat(String systemPrompt, String userPrompt) {
        if (!isConfigured()) {
            throw new IllegalStateException("AI_API_KEY is not configured");
        }

        Map<String, Object> body = Map.of(
                "model", chatModel,
                "temperature", 0.2,
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)
                )
        );

        JsonNode response;
        try {
            response = webClient.post()
                    .uri("/chat/completions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(JsonNode.class)
                    .block();
        } catch (WebClientResponseException ex) {
            throw new IllegalStateException(
                    "AI chat error (" + ex.getStatusCode().value() + "): " + ex.getResponseBodyAsString(), ex
            );
        }

        if (response == null || response.path("choices").isEmpty()) {
            return "";
        }
        return response.path("choices").get(0).path("message").path("content").asText("");
    }

    private Flux<String> extractDeltaTokens(String chunk) {
        if (chunk == null || chunk.isBlank()) {
            return Flux.empty();
        }
        String[] lines = chunk.split("\\r?\\n");
        return Flux.fromArray(lines).flatMap(line -> {
            String trimmed = line.trim();
            if (trimmed.startsWith("data:")) {
                trimmed = trimmed.substring(5).trim();
            }
            if (trimmed.isEmpty() || "[DONE]".equals(trimmed)) {
                return Flux.empty();
            }
            try {
                JsonNode node = objectMapper.readTree(trimmed);
                String content = node.path("choices").path(0).path("delta").path("content").asText("");
                return content.isEmpty() ? Flux.empty() : Flux.just(content);
            } catch (Exception ex) {
                return Flux.empty();
            }
        });
    }
}
