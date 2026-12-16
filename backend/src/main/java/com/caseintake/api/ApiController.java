package com.caseintake.api;

import com.caseintake.catalog.CatalogLoader;
import com.caseintake.config.AppProperties;
import com.caseintake.duplicates.DuplicateFinder;
import com.caseintake.duplicates.DuplicateService;
import com.caseintake.review.ReviewService;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.regex.Pattern;

/** The review UI's only way to the data. */
@RestController
@RequestMapping("/api")
public class ApiController {

    private static final Pattern SAFE_ID = Pattern.compile("^[A-Za-z0-9_-]{1,64}$");

    private final CatalogLoader catalogLoader;
    private final AppProperties properties;
    private final DocumentService documents;
    private final ReviewService reviews;
    private final DuplicateService duplicates;

    public ApiController(CatalogLoader catalogLoader, AppProperties properties, DocumentService documents, ReviewService reviews,
                         DuplicateService duplicates) {
        this.catalogLoader = catalogLoader;
        this.properties = properties;
        this.documents = documents;
        this.reviews = reviews;
        this.duplicates = duplicates;
    }

    /** Documents that describe the same case, each pair with its field-by-field comparison. */
    @GetMapping("/duplicates")
    public List<DuplicateFinder.Pair> duplicates() {
        return duplicates.pairs();
    }

    /** The catalog as the UI renders it. Loaded through the same checks the pipeline uses. */
    @GetMapping("/catalog")
    public JsonNode catalog() {
        return catalogLoader.load(properties.catalog()).raw();
    }

    @GetMapping("/documents")
    public List<DocumentService.DocumentSummary> list() {
        return documents.list();
    }

    @GetMapping("/documents/{id}")
    public DocumentService.DocumentDetail get(@PathVariable String id) {
        requireSafe(id);
        return documents.get(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No document " + id));
    }

    /**
     * A reviewer's decision on one field: {"decision": "accepted" | "rejected" | "edited" | "pending", "value": ...}.
     * "value" is required for "edited" and must pass the catalog's validation; "pending" clears the decision.
     * Returns all decisions for the document.
     */
    @PatchMapping("/documents/{id}/cases/{caseIndex}/fields/{fieldId}")
    public JsonNode review(@PathVariable String id, @PathVariable int caseIndex, @PathVariable String fieldId,
                           @RequestBody ReviewRequest request) {
        requireSafe(id);
        requireSafe(fieldId);
        if (documents.get(id).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No document " + id);
        }
        return reviews.record(id, caseIndex, fieldId, request.decision(), request.value());
    }

    public record ReviewRequest(String decision, JsonNode value) {}

    private static void requireSafe(String id) {
        if (!SAFE_ID.matcher(id).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid id");
        }
    }
}
