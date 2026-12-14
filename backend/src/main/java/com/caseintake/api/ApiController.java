package com.caseintake.api;

import com.caseintake.catalog.CatalogLoader;
import com.caseintake.config.AppProperties;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.regex.Pattern;

/** The review UI's only way to the data. */
@RestController
@RequestMapping("/api")
public class ApiController {

    private static final Pattern DOCUMENT_ID = Pattern.compile("^[A-Za-z0-9_-]{1,64}$");

    private final CatalogLoader catalogLoader;
    private final AppProperties properties;
    private final DocumentService documents;

    public ApiController(CatalogLoader catalogLoader, AppProperties properties, DocumentService documents) {
        this.catalogLoader = catalogLoader;
        this.properties = properties;
        this.documents = documents;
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
        if (!DOCUMENT_ID.matcher(id).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid document id");
        }
        return documents.get(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No document " + id));
    }
}
