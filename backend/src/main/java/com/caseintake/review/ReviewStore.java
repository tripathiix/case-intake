package com.caseintake.review;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Instant;

/**
 * Reviewer decisions, one file per document: reviews/&lt;DOCUMENT_ID&gt;.json.
 * <pre>{"document_id": "D01", "cases": {"0": {"&lt;field id&gt;": {"decision": "edited", "value": 55, "reviewed_at": "..."}}}}</pre>
 * Separate from out/, which holds what the model produced: a review never changes the model's output, so
 * replay still reproduces out/ and the UI can always show the model value next to the reviewer's.
 */
public class ReviewStore {

    private final Path dir;
    private final ObjectMapper mapper;
    private final Clock clock;

    public ReviewStore(Path dir, ObjectMapper mapper, Clock clock) {
        this.dir = dir;
        this.mapper = mapper.copy().enable(SerializationFeature.INDENT_OUTPUT);
        this.clock = clock;
    }

    /** The decisions for one document, keyed by case index, then field id. Empty when nothing is reviewed. */
    public synchronized ObjectNode casesOf(String documentId) {
        return (ObjectNode) read(documentId).get("cases");
    }

    /** Records (or, for PENDING, clears) one decision and returns the document's decisions after the change. */
    public synchronized ObjectNode record(String documentId, int caseIndex, String fieldId, ReviewDecision decision, JsonNode value) {
        ObjectNode file = read(documentId);
        ObjectNode cases = (ObjectNode) file.get("cases");
        String key = String.valueOf(caseIndex);
        ObjectNode fields = cases.has(key) ? (ObjectNode) cases.get(key) : cases.putObject(key);

        if (decision == ReviewDecision.PENDING) {
            fields.remove(fieldId);
            if (fields.isEmpty()) {
                cases.remove(key);
            }
        } else {
            ObjectNode entry = mapper.createObjectNode();
            entry.put("decision", decision.json());
            if (decision == ReviewDecision.EDITED) {
                entry.set("value", value);
            }
            entry.put("reviewed_at", Instant.now(clock).toString());
            fields.set(fieldId, entry);
        }
        write(documentId, file);
        return cases;
    }

    private ObjectNode read(String documentId) {
        Path path = pathFor(documentId);
        if (!Files.exists(path)) {
            ObjectNode empty = mapper.createObjectNode();
            empty.put("document_id", documentId);
            empty.putObject("cases");
            return empty;
        }
        try {
            JsonNode node = mapper.readTree(path.toFile());
            if (!node.isObject() || !node.path("cases").isObject()) {
                throw new IllegalStateException("Review file " + path + " is not in the expected shape");
            }
            return (ObjectNode) node;
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + path, e);
        }
    }

    /** Writes through a temporary file, so a crash never leaves a half-written review file. */
    private void write(String documentId, ObjectNode file) {
        Path path = pathFor(documentId);
        try {
            Files.createDirectories(dir);
            Path tmp = Files.createTempFile(dir, documentId, ".tmp");
            mapper.writeValue(tmp.toFile(), file);
            Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write " + path, e);
        }
    }

    private Path pathFor(String documentId) {
        return dir.resolve(documentId + ".json");
    }
}
