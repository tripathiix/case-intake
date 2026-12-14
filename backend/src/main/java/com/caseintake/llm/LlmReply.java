package com.caseintake.llm;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * The model's answer. {@code requestBody} and {@code responseBody} are the raw HTTP bodies, kept for the
 * fixture; they never contain the API key, which travels only in a header.
 */
public record LlmReply(String provider, String model, String text, JsonNode requestBody, JsonNode responseBody) {

    /** provider/model, as the output schema writes it. */
    public String modelId() {
        return provider + "/" + model;
    }
}
