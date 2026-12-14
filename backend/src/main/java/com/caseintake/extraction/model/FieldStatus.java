package com.caseintake.extraction.model;

import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;
import java.util.Optional;

/** The status of one field in one case, as defined by the output schema. */
public enum FieldStatus {
    EXTRACTED("extracted"),
    UNKNOWN("unknown"),
    CONFLICT("conflict");

    private final String json;

    FieldStatus(String json) {
        this.json = json;
    }

    @JsonValue
    public String json() {
        return json;
    }

    public static Optional<FieldStatus> fromJson(String value) {
        return Arrays.stream(values()).filter(s -> s.json.equals(value)).findFirst();
    }
}
