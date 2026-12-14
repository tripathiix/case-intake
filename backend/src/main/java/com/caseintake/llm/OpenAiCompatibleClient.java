package com.caseintake.llm;

import com.caseintake.config.AppProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/**
 * Any OpenAI-compatible chat completions endpoint (OpenAI, Groq, OpenRouter, a local Ollama...).
 * Selected with caseintake.llm.provider=openai plus base-url and model; the key comes from LLM_API_KEY.
 */
public class OpenAiCompatibleClient implements LlmClient {

    public static final String PROVIDER = "openai";

    private final AppProperties.Llm config;
    private final ObjectMapper mapper;
    private final RateLimitedHttp http;

    public OpenAiCompatibleClient(AppProperties.Llm config, ObjectMapper mapper) {
        if (config.apiKey() == null || config.apiKey().isBlank()) {
            throw new LlmException("No API key: set the LLM_API_KEY environment variable, or run in replay mode.");
        }
        this.config = config;
        this.mapper = mapper;
        this.http = new RateLimitedHttp(config.timeout(), config.minInterval(), config.maxRetries());
    }

    @Override
    public LlmReply complete(LlmRequest request) {
        ObjectNode body = mapper.createObjectNode();
        body.put("model", config.model());
        body.put("temperature", 0);
        body.putObject("response_format").put("type", "json_object");
        ArrayNode messages = body.putArray("messages");
        messages.addObject().put("role", "system").put("content", request.systemPrompt());
        messages.addObject().put("role", "user").put("content", request.userPrompt());

        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(config.baseUrl() + "/chat/completions"))
                .timeout(config.timeout())
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + config.apiKey())
                .POST(HttpRequest.BodyPublishers.ofString(write(body)))
                .build();

        HttpResponse<String> response = http.send(httpRequest, PROVIDER + " " + request.documentId());
        JsonNode responseBody = read(response.body());
        String text = responseBody.path("choices").path(0).path("message").path("content").asText("");
        if (text.isBlank()) {
            throw new LlmException(PROVIDER + " " + request.documentId() + ": empty reply");
        }
        return new LlmReply(PROVIDER, config.model(), text, body, responseBody);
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
