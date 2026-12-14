package com.caseintake.catalog;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The field catalog: the single source of truth for field ids, types, options and validation.
 * {@code raw} is the file as read, served unchanged to the UI.
 */
public record Catalog(
        String version,
        Map<String, String> statuses,
        List<String> confidenceLevels,
        List<Section> sections,
        List<FieldDefinition> fields,
        JsonNode raw) {

    public record Section(String id, String label) {}

    public record Option(String code, String label) {}

    /** Validation keys the catalog may use. Absent keys are null. */
    public record Validation(String pattern, Double min, Double max) {
        public static final Validation NONE = new Validation(null, null, null);
    }

    public record FieldDefinition(
            String id,
            String label,
            String section,
            FieldType type,
            List<Option> options,
            Validation validation,
            String guidance) {

        public boolean hasOption(String code) {
            return options.stream().anyMatch(o -> o.code().equals(code));
        }
    }

    public Optional<FieldDefinition> field(String id) {
        return fields.stream().filter(f -> f.id().equals(id)).findFirst();
    }

    public boolean isConfidenceLevel(String level) {
        return confidenceLevels.contains(level);
    }
}
