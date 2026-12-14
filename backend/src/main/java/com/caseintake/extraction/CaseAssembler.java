package com.caseintake.extraction;

import com.caseintake.catalog.Catalog;
import com.caseintake.catalog.ValueValidator;
import com.caseintake.extraction.model.ExtractionOutput.CaseResult;
import com.caseintake.extraction.model.FieldResult;
import com.caseintake.extraction.model.FieldStatus;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Builds the output cases from a model reply, field by field, in catalog order.
 * <p>
 * Every catalog field appears in every case. A model value becomes {@code extracted} only if it passes the
 * catalog's validation, has a confidence level the catalog knows, and at least one of its quotes is found in
 * the document. Otherwise the field is {@code unknown} and its note says why: a reviewer can fill a gap,
 * but cannot spot a wrong value that looks right.
 */
@Component
public class CaseAssembler {

    static final String NOTE_NOT_COVERED =
            "No result for this field in the model response (a field added to the catalog after the response was recorded is reported this way).";

    private static final Logger log = LoggerFactory.getLogger(CaseAssembler.class);

    private final ValueValidator validator;
    private final QuoteLocator locator;

    public CaseAssembler(ValueValidator validator, QuoteLocator locator) {
        this.validator = validator;
        this.locator = locator;
    }

    public List<CaseResult> assemble(Catalog catalog, String documentId, String text, ModelReply reply) {
        List<CaseResult> cases = new ArrayList<>();
        for (ModelReply.ModelCase modelCase : reply.cases()) {
            Map<String, FieldResult> fields = new LinkedHashMap<>();
            for (Catalog.FieldDefinition field : catalog.fields()) {
                fields.put(field.id(), field(catalog, field, text, modelCase.fields().get(field.id())));
            }
            modelCase.fields().keySet().stream()
                    .filter(id -> catalog.field(id).isEmpty())
                    .forEach(id -> log.warn("{}: model returned field '{}' which is not in the catalog; ignored", documentId, id));
            cases.add(new CaseResult(cases.size(), modelCase.label(), fields));
        }
        return cases;
    }

    FieldResult field(Catalog catalog, Catalog.FieldDefinition field, String text, JsonNode answer) {
        if (answer == null || !answer.isObject()) {
            return FieldResult.unknown(NOTE_NOT_COVERED);
        }
        String modelNote = textOrNull(answer.get("note"));
        Optional<FieldStatus> status = FieldStatus.fromJson(answer.path("status").asText());
        if (status.isEmpty()) {
            return FieldResult.unknown("Model returned an invalid status " + answer.get("status") + ".");
        }
        return switch (status.get()) {
            case UNKNOWN -> FieldResult.unknown(modelNote);
            case CONFLICT -> FieldResult.conflict(modelNote != null ? modelNote : "The document states incompatible values.");
            case EXTRACTED -> extracted(catalog, field, text, answer, modelNote);
        };
    }

    private FieldResult extracted(Catalog catalog, Catalog.FieldDefinition field, String text, JsonNode answer, String modelNote) {
        ValueValidator.Result checked = validator.validate(field, answer.get("value"));
        if (!checked.isValid()) {
            return FieldResult.unknown("Model value " + answer.get("value") + " rejected by the catalog: " + checked.rejection() + ".");
        }

        String confidence = answer.path("confidence").asText();
        if (!catalog.isConfidenceLevel(confidence)) {
            return FieldResult.unknown("Model value " + checked.value() + " has no valid confidence (" + answer.get("confidence") + ").");
        }

        List<String> quotes = new ArrayList<>();
        answer.path("quotes").forEach(q -> {
            if (q.isTextual()) {
                quotes.add(q.asText());
            }
        });
        QuoteLocator.Located located = locator.locateAll(text, quotes);
        if (located.found().isEmpty()) {
            return FieldResult.unknown("Model value " + checked.value() + " dropped: no quote found in the document "
                    + (quotes.isEmpty() ? "(model gave none)." : located.missing() + "."));
        }

        String note = modelNote;
        if (!located.missing().isEmpty()) {
            String dropped = "Quotes not found in the document and dropped: " + located.missing() + ".";
            note = note == null ? dropped : note + " " + dropped;
        }
        return FieldResult.extracted(checked.value(), confidence, located.found(), note);
    }

    private static String textOrNull(JsonNode node) {
        return node != null && node.isTextual() && !node.asText().isBlank() ? node.asText().strip() : null;
    }
}
