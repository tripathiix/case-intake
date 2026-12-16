package com.caseintake.api;

import com.caseintake.catalog.Catalog;
import com.caseintake.catalog.CatalogLoader;
import com.caseintake.config.AppProperties;
import com.caseintake.documents.DocumentFolder;
import com.caseintake.extraction.OutputStore;
import com.caseintake.extraction.model.FieldStatus;
import com.caseintake.review.ReviewService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Serves the committed outputs, their documents and the reviewer's decisions. Reads the files on each request. */
@Service
public class DocumentService {

    private final DocumentFolder documents;
    private final OutputStore outputs;
    private final ReviewService reviews;
    private final CatalogLoader catalogLoader;
    private final AppProperties properties;

    public DocumentService(AppProperties properties, ObjectMapper mapper, ReviewService reviews, CatalogLoader catalogLoader) {
        this.documents = new DocumentFolder(properties.documents());
        this.outputs = new OutputStore(properties.out(), mapper);
        this.reviews = reviews;
        this.catalogLoader = catalogLoader;
        this.properties = properties;
    }

    public List<DocumentSummary> list() {
        Catalog catalog = catalogLoader.load(properties.catalog());
        List<DocumentSummary> list = new ArrayList<>();
        for (String id : documents.ids()) {
            documents.find(id).ifPresent(doc -> {
                Optional<JsonNode> output = outputs.read(id);
                Counts counts = output.map(o -> count(catalog, o, reviews.reviewsOf(id))).orElse(Counts.NONE);
                list.add(new DocumentSummary(id, doc.title(),
                        output.map(o -> o.path("cases").size()).orElse(0),
                        output.map(DocumentService::flags).orElse(List.of()),
                        output.isPresent(),
                        counts.fields, counts.reviewed, counts.conflicts, counts.unknowns, counts.uncertain));
            });
        }
        return list;
    }

    public Optional<DocumentDetail> get(String id) {
        if (!documents.ids().contains(id)) {
            return Optional.empty();
        }
        return documents.find(id).map(doc -> new DocumentDetail(
                doc.id(), doc.title(), doc.text().orElse(null), outputs.read(id).orElse(null), reviews.reviewsOf(id)));
    }

    /** Counts over every catalog field of every case. "Uncertain" is an extracted value below the catalog's top confidence level. */
    static Counts count(Catalog catalog, JsonNode output, JsonNode reviewsByCase) {
        String topLevel = catalog.confidenceLevels().get(0);
        int fields = 0, reviewed = 0, conflicts = 0, unknowns = 0, uncertain = 0;
        JsonNode cases = output.path("cases");
        for (int i = 0; i < cases.size(); i++) {
            JsonNode caseFields = cases.get(i).path("fields");
            JsonNode caseReviews = reviewsByCase.path(String.valueOf(i));
            for (Catalog.FieldDefinition f : catalog.fields()) {
                fields++;
                if (caseReviews.has(f.id())) {
                    reviewed++;
                }
                JsonNode result = caseFields.path(f.id());
                FieldStatus status = FieldStatus.fromJson(result.path("status").asText()).orElse(FieldStatus.UNKNOWN);
                switch (status) {
                    case CONFLICT -> conflicts++;
                    case UNKNOWN -> unknowns++;
                    case EXTRACTED -> {
                        if (!topLevel.equals(result.path("confidence").asText(topLevel))) {
                            uncertain++;
                        }
                    }
                }
            }
        }
        return new Counts(fields, reviewed, conflicts, unknowns, uncertain);
    }

    private static List<String> flags(JsonNode output) {
        List<String> flags = new ArrayList<>();
        output.path("flags").forEach(f -> flags.add(f.asText()));
        return flags;
    }

    record Counts(int fields, int reviewed, int conflicts, int unknowns, int uncertain) {
        static final Counts NONE = new Counts(0, 0, 0, 0, 0);
    }

    /**
     * One row of the document list. {@code processed} is false when the pipeline has not written an output yet.
     * {@code fieldCount} counts catalog fields over all cases; the other counts are subsets of it.
     */
    public record DocumentSummary(String id, String title, int caseCount, List<String> flags, boolean processed,
                                  int fieldCount, int reviewedCount, int conflictCount, int unknownCount, int uncertainCount) {}

    /**
     * A document's text (null when it has no text layer), its extraction output (null when not processed) and
     * the reviewer's decisions keyed by case index, then field id.
     */
    public record DocumentDetail(String id, String title, String text, JsonNode extraction, JsonNode reviews) {}
}
