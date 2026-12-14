package com.caseintake.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Reads and checks the catalog file. Anything the code cannot honour fails here, loudly, before any model call. */
@Component
public class CatalogLoader {

    private final ObjectMapper mapper;

    public CatalogLoader(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public Catalog load(Path path) {
        JsonNode root;
        try {
            root = mapper.readTree(path.toFile());
        } catch (IOException e) {
            throw new CatalogException("Cannot read catalog " + path + ": " + e.getMessage(), e);
        }
        return parse(root, path.toString());
    }

    public Catalog parse(JsonNode root, String source) {
        String version = requiredText(root, "catalog_version", source);

        Map<String, String> statuses = new LinkedHashMap<>();
        root.path("statuses").fields().forEachRemaining(e -> statuses.put(e.getKey(), e.getValue().asText()));

        List<String> confidence = new ArrayList<>();
        root.path("confidence_levels").forEach(n -> confidence.add(n.asText()));
        if (confidence.isEmpty()) {
            throw new CatalogException(source + ": confidence_levels is missing or empty");
        }

        List<Catalog.Section> sections = new ArrayList<>();
        root.path("sections").forEach(n -> sections.add(
                new Catalog.Section(requiredText(n, "id", source), requiredText(n, "label", source))));
        Set<String> sectionIds = new HashSet<>();
        sections.forEach(s -> sectionIds.add(s.id()));

        List<Catalog.FieldDefinition> fields = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (JsonNode f : root.path("fields")) {
            Catalog.FieldDefinition def = parseField(f, source);
            if (!seen.add(def.id())) {
                throw new CatalogException(source + ": duplicate field id '" + def.id() + "'");
            }
            if (!sectionIds.contains(def.section())) {
                throw new CatalogException(source + ": field '" + def.id() + "' names unknown section '" + def.section() + "'");
            }
            fields.add(def);
        }
        if (fields.isEmpty()) {
            throw new CatalogException(source + ": no fields");
        }
        return new Catalog(version, Map.copyOf(statuses), List.copyOf(confidence), List.copyOf(sections), List.copyOf(fields), root);
    }

    private Catalog.FieldDefinition parseField(JsonNode f, String source) {
        String id = requiredText(f, "id", source);
        FieldType type = FieldType.fromCatalog(requiredText(f, "type", source));

        List<Catalog.Option> options = new ArrayList<>();
        f.path("options").forEach(o -> options.add(
                new Catalog.Option(requiredText(o, "code", source), requiredText(o, "label", source))));
        if (type.hasOptions() && options.isEmpty()) {
            throw new CatalogException(source + ": field '" + id + "' is " + type.catalogName() + " but has no options");
        }

        JsonNode v = f.path("validation");
        Catalog.Validation validation = v.isMissingNode() ? Catalog.Validation.NONE : new Catalog.Validation(
                v.hasNonNull("pattern") ? v.get("pattern").asText() : null,
                v.hasNonNull("min") ? v.get("min").asDouble() : null,
                v.hasNonNull("max") ? v.get("max").asDouble() : null);

        return new Catalog.FieldDefinition(
                id,
                requiredText(f, "label", source),
                requiredText(f, "section", source),
                type,
                List.copyOf(options),
                validation,
                f.path("guidance").asText(""));
    }

    private static String requiredText(JsonNode node, String key, String source) {
        JsonNode v = node.get(key);
        if (v == null || !v.isTextual() || v.asText().isBlank()) {
            throw new CatalogException(source + ": missing text '" + key + "' in " + node);
        }
        return v.asText();
    }
}
