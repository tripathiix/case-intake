package com.caseintake.api;

import com.caseintake.config.AppProperties;
import com.caseintake.documents.DocumentFolder;
import com.caseintake.extraction.OutputStore;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Serves the committed outputs and their documents. Reads the files on each request: no database, no cache. */
@Service
public class DocumentService {

    private final DocumentFolder documents;
    private final OutputStore outputs;

    public DocumentService(AppProperties properties, ObjectMapper mapper) {
        this.documents = new DocumentFolder(properties.documents());
        this.outputs = new OutputStore(properties.out(), mapper);
    }

    public List<DocumentSummary> list() {
        List<DocumentSummary> list = new ArrayList<>();
        for (String id : documents.ids()) {
            documents.find(id).ifPresent(doc -> {
                Optional<JsonNode> output = outputs.read(id);
                list.add(new DocumentSummary(id, doc.title(),
                        output.map(o -> o.path("cases").size()).orElse(0),
                        output.map(DocumentService::flags).orElse(List.of()),
                        output.isPresent()));
            });
        }
        return list;
    }

    public Optional<DocumentDetail> get(String id) {
        if (!documents.ids().contains(id)) {
            return Optional.empty();
        }
        return documents.find(id).map(doc -> new DocumentDetail(
                doc.id(), doc.title(), doc.text().orElse(null), outputs.read(id).orElse(null)));
    }

    private static List<String> flags(JsonNode output) {
        List<String> flags = new ArrayList<>();
        output.path("flags").forEach(f -> flags.add(f.asText()));
        return flags;
    }

    /** One row of the document list. {@code processed} is false when the pipeline has not written an output yet. */
    public record DocumentSummary(String id, String title, int caseCount, List<String> flags, boolean processed) {}

    /** A document's text (null when it has no text layer) and its extraction output (null when not processed). */
    public record DocumentDetail(String id, String title, String text, JsonNode extraction) {}
}
