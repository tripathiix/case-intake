package com.caseintake.extraction;

import com.caseintake.catalog.Catalog;
import com.caseintake.llm.LlmRequest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Builds the model request for one document. The rules live in prompts/system-prompt.md; everything about
 * fields (ids, labels, types, options, validation, guidance) is rendered from the catalog, so a catalog change
 * reaches the prompt without a code change.
 */
@Component
public class PromptBuilder {

    private static final String TEMPLATE_PATH = "prompts/system-prompt.md";
    /** Document-level flag names recommended by schema/extraction.schema.json. */
    static final List<String> RECOMMENDED_FLAGS =
            List.of("no_adverse_event", "multiple_patients", "unsupported_format", "possible_duplicate");

    private final String template;

    public PromptBuilder() {
        try {
            this.template = new ClassPathResource(TEMPLATE_PATH).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + TEMPLATE_PATH, e);
        }
    }

    public LlmRequest build(Catalog catalog, String documentId, String text) {
        String system = template
                .replace("{{STATUSES}}", statuses(catalog))
                .replace("{{CONFIDENCE}}", String.join(", ", catalog.confidenceLevels()))
                .replace("{{FLAGS}}", String.join(", ", RECOMMENDED_FLAGS))
                .replace("{{FIELDS}}", fields(catalog));
        String user = "Document " + documentId + ":\n<document>\n" + text + "\n</document>";
        return new LlmRequest(documentId, system, user);
    }

    private static String statuses(Catalog catalog) {
        return catalog.statuses().entrySet().stream()
                .sorted(java.util.Map.Entry.comparingByKey())
                .map(e -> "   - " + e.getKey() + ": " + e.getValue())
                .collect(Collectors.joining("\n"));
    }

    private static String fields(Catalog catalog) {
        StringBuilder out = new StringBuilder();
        for (Catalog.Section section : catalog.sections()) {
            List<Catalog.FieldDefinition> inSection = catalog.fields().stream()
                    .filter(f -> f.section().equals(section.id()))
                    .toList();
            if (inSection.isEmpty()) {
                continue;
            }
            out.append("## ").append(section.label()).append("\n\n");
            for (Catalog.FieldDefinition f : inSection) {
                out.append("- `").append(f.id()).append("` (").append(f.label()).append("). Type: ").append(f.type().catalogName()).append('.');
                if (!f.options().isEmpty()) {
                    out.append(" Option codes: ").append(f.options().stream()
                            .map(o -> o.code() + " (" + o.label() + ")")
                            .collect(Collectors.joining(", "))).append('.');
                }
                Catalog.Validation v = f.validation();
                if (v.pattern() != null) {
                    out.append(" Must match the regular expression ").append(v.pattern()).append('.');
                }
                if (v.min() != null) {
                    out.append(" Minimum ").append(format(v.min())).append('.');
                }
                if (v.max() != null) {
                    out.append(" Maximum ").append(format(v.max())).append('.');
                }
                if (!f.guidance().isBlank()) {
                    out.append(' ').append(f.guidance());
                }
                out.append('\n');
            }
            out.append('\n');
        }
        return out.toString().stripTrailing();
    }

    private static String format(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }
}
