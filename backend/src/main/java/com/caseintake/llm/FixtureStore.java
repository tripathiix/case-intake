package com.caseintake.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Recorded model exchanges, one file per document: fixtures/&lt;DOCUMENT_ID&gt;.json.
 * <p>
 * Keyed by document id, not by a hash of the prompt, so replay still runs after the catalog (and therefore the
 * prompt) changes: the recorded answer is re-checked against the new catalog instead.
 * The file holds the raw request and response bodies; the API key is sent in a header and never appears in them.
 */
public class FixtureStore {

    private final Path dir;
    private final ObjectMapper mapper;

    public FixtureStore(Path dir, ObjectMapper mapper) {
        this.dir = dir;
        this.mapper = mapper.copy().enable(SerializationFeature.INDENT_OUTPUT);
    }

    public Path pathFor(String documentId) {
        return dir.resolve(documentId + ".json");
    }

    public void save(LlmRequest request, LlmReply reply) {
        ObjectNode fixture = mapper.createObjectNode();
        fixture.put("document_id", request.documentId());
        fixture.put("provider", reply.provider());
        fixture.put("model", reply.model());
        fixture.set("request", reply.requestBody());
        fixture.set("response", reply.responseBody());
        fixture.put("response_text", reply.text());
        try {
            Files.createDirectories(dir);
            mapper.writeValue(pathFor(request.documentId()).toFile(), fixture);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write fixture for " + request.documentId(), e);
        }
    }

    public Optional<LlmReply> load(String documentId) {
        Path path = pathFor(documentId);
        if (!Files.exists(path)) {
            return Optional.empty();
        }
        try {
            JsonNode f = mapper.readTree(path.toFile());
            return Optional.of(new LlmReply(
                    f.path("provider").asText(),
                    f.path("model").asText(),
                    f.path("response_text").asText(),
                    f.path("request"),
                    f.path("response")));
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read fixture " + path, e);
        }
    }
}
