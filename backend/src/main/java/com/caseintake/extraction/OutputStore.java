package com.caseintake.extraction;

import com.caseintake.extraction.model.ExtractionOutput;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/** Reads and writes out/&lt;DOCUMENT_ID&gt;.json. */
public class OutputStore {

    private final Path dir;
    private final ObjectMapper mapper;

    public OutputStore(Path dir, ObjectMapper mapper) {
        this.dir = dir;
        this.mapper = mapper.copy().enable(SerializationFeature.INDENT_OUTPUT);
    }

    public Path write(ExtractionOutput output) {
        Path path = dir.resolve(output.documentId() + ".json");
        try {
            Files.createDirectories(dir);
            mapper.writeValue(path.toFile(), output);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write " + path, e);
        }
        return path;
    }

    public Optional<JsonNode> read(String documentId) {
        Path path = dir.resolve(documentId + ".json");
        if (!Files.exists(path)) {
            return Optional.empty();
        }
        try {
            return Optional.of(mapper.readTree(path.toFile()));
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + path, e);
        }
    }
}
