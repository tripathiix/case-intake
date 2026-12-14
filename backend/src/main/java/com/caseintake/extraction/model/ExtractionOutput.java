package com.caseintake.extraction.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Map;

/** The output file for one document, in the shape of schema/extraction.schema.json. {@code model} is absent when no model was called. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ExtractionOutput(
        @JsonProperty("document_id") String documentId,
        @JsonProperty("catalog_version") String catalogVersion,
        String model,
        List<String> flags,
        List<CaseResult> cases) {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record CaseResult(
            @JsonProperty("case_index") int caseIndex,
            String label,
            Map<String, FieldResult> fields) {}
}
