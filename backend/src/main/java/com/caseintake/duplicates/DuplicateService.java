package com.caseintake.duplicates;

import com.caseintake.catalog.Catalog;
import com.caseintake.catalog.CatalogLoader;
import com.caseintake.config.AppProperties;
import com.caseintake.documents.DocumentFolder;
import com.caseintake.extraction.OutputStore;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Duplicate detection over every document that has an output. Works from out/ only, so replay reproduces
 * out/duplicates.json exactly, and the UI sees the same pairs the file lists.
 */
@Service
public class DuplicateService {

    public static final String FILE = "duplicates.json";

    private final DuplicateFinder finder;
    private final CatalogLoader catalogLoader;
    private final AppProperties properties;
    private final ObjectMapper mapper;

    public DuplicateService(DuplicateFinder finder, CatalogLoader catalogLoader, AppProperties properties, ObjectMapper mapper) {
        this.finder = finder;
        this.catalogLoader = catalogLoader;
        this.properties = properties;
        this.mapper = mapper;
    }

    /** Duplicate pairs with their field-by-field comparison, for the UI. */
    public List<DuplicateFinder.Pair> pairs() {
        return finder.duplicatePairs(catalog(), outputs());
    }

    /** The out/duplicates.json document, as the schema describes it. */
    public ObjectNode file() {
        ObjectNode root = mapper.createObjectNode();
        ArrayNode groups = root.putArray("groups");
        for (DuplicateFinder.Group g : finder.groups(catalog(), outputs())) {
            ObjectNode node = groups.addObject();
            g.documentIds().forEach(node.putArray("document_ids")::add);
            node.put("confidence", g.confidence());
            node.put("reason", g.reason());
        }
        return root;
    }

    public Path write() {
        Path path = properties.out().resolve(FILE);
        try {
            Files.createDirectories(properties.out());
            mapper.copy().enable(SerializationFeature.INDENT_OUTPUT).writeValue(path.toFile(), file());
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write " + path, e);
        }
        return path;
    }

    private Catalog catalog() {
        return catalogLoader.load(properties.catalog());
    }

    private Map<String, JsonNode> outputs() {
        OutputStore store = new OutputStore(properties.out(), mapper);
        Map<String, JsonNode> outputs = new TreeMap<>();
        for (String id : new DocumentFolder(properties.documents()).ids()) {
            store.read(id).ifPresent(o -> outputs.put(id, o));
        }
        return outputs;
    }
}
