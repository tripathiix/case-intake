package com.caseintake.llm;

import com.caseintake.config.AppProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/**
 * Google Gemini, generateContent endpoint, JSON output mode, temperature 0.
 * The API key goes in the x-goog-api-key header, never in the URL, so it cannot leak into logs or fixtures.
 */
public class GeminiClient implements LlmClient {

    public static final String PROVIDER = "gemini";

    private final AppProperties.Llm config;
    private final ObjectMapper mapper;
    private final RateLimitedHttp http;

    public GeminiClient(AppProperties.Llm config, ObjectMapper mapper) {
        if (config.apiKey() == null || config.apiKey().isBlank()) {
            throw new LlmException("No API key: set the GEMINI_API_KEY environment variable, or run in replay mode.");
        }
        this.config = config;
        this.mapper = mapper;
        this.http = new RateLimitedHttp(config.timeout(), config.minInterval(), config.maxRetries());
    }

    @Override
    public LlmReply complete(LlmRequest request) {
        ObjectNode body = mapper.createObjectNode();
        body.putObject("systemInstruction").putArray("parts").addObject().put("text", request.systemPrompt());
        ObjectNode content = body.putArray("contents").addObject();
        content.put("role", "user");
        content.putArray("parts").addObject().put("text", request.userPrompt());
        body.putObject("generationConfig")
                .put("temperature", 0)
                .put("responseMimeType", "application/json");

        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(config.baseUrl() + "/models/" + config.model() + ":generateContent"))
                .timeout(config.timeout())
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", config.apiKey())
                .POST(HttpRequest.BodyPublishers.ofString(write(body)))
                .build();

        HttpResponse<String> response = http.send(httpRequest, PROVIDER + " " + request.documentId());
        JsonNode responseBody = read(response.body());
        return new LlmReply(PROVIDER, config.model(), text(responseBody, request.documentId()), body, responseBody);
    }

    private static String text(JsonNode response, String documentId) {
        JsonNode candidate = response.path("candidates").path(0);
        StringBuilder text = new StringBuilder();
        candidate.path("content").path("parts").forEach(p -> {
            if (!p.path("thought").asBoolean(false)) {
                text.append(p.path("text").asText(""));
            }
        });
        if (text.isEmpty()) {
            String reason = candidate.path("finishReason").asText(response.path("promptFeedback").toString());
            throw new LlmException(PROVIDER + " " + documentId + ": empty reply (" + reason + ")");
        }
        return text.toString();
    }

    private String write(JsonNode node) {
        try {
            return mapper.writeValueAsString(node);
        } catch (JsonProcessingException e) {
            throw new LlmException("Cannot serialise request", e);
        }
    }

    private JsonNode read(String body) {
        try {
            return mapper.readTree(body);
        } catch (JsonProcessingException e) {
            throw new LlmException(PROVIDER + ": response is not JSON: " + e.getOriginalMessage(), e);
        }
    }
}
