package com.caseintake.review;

import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;
import java.util.Optional;

/** What a reviewer decided about one field. PENDING clears an earlier decision. */
public enum ReviewDecision {
    ACCEPTED("accepted"),
    REJECTED("rejected"),
    EDITED("edited"),
    PENDING("pending");

    private final String json;

    ReviewDecision(String json) {
        this.json = json;
    }

    @JsonValue
    public String json() {
        return json;
    }

    public static Optional<ReviewDecision> fromJson(String value) {
        return Arrays.stream(values()).filter(d -> d.json.equals(value)).findFirst();
    }
}
