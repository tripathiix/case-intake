package com.caseintake.extraction;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Turns the model's reply text into a {@link ModelReply}. A reply that is not the agreed JSON shape is an error. */
@Component
public class ModelReplyParser {

    private final ObjectMapper mapper;

    public ModelReplyParser(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public ModelReply parse(String text) {
        JsonNode root;
        try {
            root = mapper.readTree(stripCodeFence(text));
        } catch (JsonProcessingException e) {
            throw new ModelReplyException("Model reply is not valid JSON: " + e.getOriginalMessage());
        }
        if (root == null || !root.isObject()) {
            throw new ModelReplyException("Model reply is not a JSON object");
        }
        JsonNode cases = root.path("cases");
        if (!cases.isArray()) {
            throw new ModelReplyException("Model reply has no 'cases' list");
        }

        List<String> flags = new ArrayList<>();
        root.path("flags").forEach(f -> {
            if (f.isTextual() && !f.asText().isBlank()) {
                flags.add(f.asText().strip());
            }
        });

        List<ModelReply.ModelCase> parsed = new ArrayList<>();
        for (JsonNode c : cases) {
            Map<String, JsonNode> fields = new LinkedHashMap<>();
            c.path("fields").fields().forEachRemaining(e -> fields.put(e.getKey(), e.getValue()));
            String label = c.path("label").isTextual() ? c.get("label").asText().strip() : null;
            parsed.add(new ModelReply.ModelCase(label == null || label.isEmpty() ? null : label, fields));
        }
        return new ModelReply(List.copyOf(flags), List.copyOf(parsed));
    }

    /** Some models wrap JSON in a markdown fence even when asked not to. */
    static String stripCodeFence(String text) {
        String t = text.strip();
        if (t.startsWith("```")) {
            int firstNewline = t.indexOf('\n');
            int lastFence = t.lastIndexOf("```");
            if (firstNewline > 0 && lastFence > firstNewline) {
                return t.substring(firstNewline + 1, lastFence).strip();
            }
        }
        return t;
    }

    public static class ModelReplyException extends RuntimeException {
        public ModelReplyException(String message) {
            super(message);
        }
    }
}
