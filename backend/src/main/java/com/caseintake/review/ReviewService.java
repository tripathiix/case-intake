package com.caseintake.review;

import com.caseintake.catalog.Catalog;
import com.caseintake.catalog.CatalogLoader;
import com.caseintake.catalog.ValueValidator;
import com.caseintake.config.AppProperties;
import com.caseintake.extraction.OutputStore;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;

/**
 * Checks and records reviewer decisions. An edited value must pass the same catalog validation as a model
 * value: a reviewer cannot store a value the catalog would reject.
 */
@Service
public class ReviewService {

    private final CatalogLoader catalogLoader;
    private final ValueValidator validator;
    private final AppProperties properties;
    private final OutputStore outputs;
    private final ReviewStore store;

    public ReviewService(CatalogLoader catalogLoader, ValueValidator validator, AppProperties properties, ObjectMapper mapper) {
        this.catalogLoader = catalogLoader;
        this.validator = validator;
        this.properties = properties;
        this.outputs = new OutputStore(properties.out(), mapper);
        this.store = new ReviewStore(properties.reviews(), mapper, Clock.systemUTC());
    }

    public ObjectNode reviewsOf(String documentId) {
        return store.casesOf(documentId);
    }

    public ObjectNode record(String documentId, int caseIndex, String fieldId, String decisionName, JsonNode value) {
        JsonNode output = outputs.read(documentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No extraction output for " + documentId));
        if (caseIndex < 0 || caseIndex >= output.path("cases").size()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, documentId + " has no case " + caseIndex);
        }
        Catalog catalog = catalogLoader.load(properties.catalog());
        Catalog.FieldDefinition field = catalog.field(fieldId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No field " + fieldId + " in the catalog"));
        ReviewDecision decision = ReviewDecision.fromJson(decisionName)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown decision '" + decisionName + "'"));

        JsonNode stored = null;
        if (decision == ReviewDecision.EDITED) {
            ValueValidator.Result checked = validator.validate(field, value);
            if (!checked.isValid()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field.label() + ": " + checked.rejection());
            }
            stored = checked.value();
        }
        return store.record(documentId, caseIndex, fieldId, decision, stored);
    }
}
