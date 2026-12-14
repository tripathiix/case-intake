package com.caseintake.extraction;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;

/** The model's answer for one document, parsed but not yet checked. Field entries stay raw JSON until checked. */
public record ModelReply(List<String> flags, List<ModelCase> cases) {

    public record ModelCase(String label, Map<String, JsonNode> fields) {}
}
