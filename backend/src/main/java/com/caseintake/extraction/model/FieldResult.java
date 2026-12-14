package com.caseintake.extraction.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

/** One field of one case in the output file. Value, confidence and provenance are present only when extracted. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record FieldResult(
        FieldStatus status,
        JsonNode value,
        String confidence,
        List<Provenance> provenance,
        String note) {

    public static FieldResult extracted(JsonNode value, String confidence, List<Provenance> provenance, String note) {
        return new FieldResult(FieldStatus.EXTRACTED, value, confidence, List.copyOf(provenance), note);
    }

    public static FieldResult unknown(String note) {
        return new FieldResult(FieldStatus.UNKNOWN, null, null, null, note);
    }

    public static FieldResult conflict(String note) {
        return new FieldResult(FieldStatus.CONFLICT, null, null, null, note);
    }
}
