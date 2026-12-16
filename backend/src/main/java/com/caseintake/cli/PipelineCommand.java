package com.caseintake.cli;

import com.caseintake.catalog.Catalog;
import com.caseintake.catalog.CatalogLoader;
import com.caseintake.config.AppProperties;
import com.caseintake.documents.DocumentFolder;
import com.caseintake.documents.SourceDocument;
import com.caseintake.duplicates.DuplicateService;
import com.caseintake.extraction.ExtractionPipeline;
import com.caseintake.extraction.OutputStore;
import com.caseintake.extraction.model.ExtractionOutput;
import com.caseintake.extraction.model.FieldStatus;
import com.caseintake.llm.LlmClient;
import com.caseintake.llm.LlmClientFactory;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The pipeline command. Runs when the application starts with --mode=extract (live model, records fixtures)
 * or --mode=replay (fixtures only, no network). Optional --only=D01,D02 limits the documents.
 * Writes out/&lt;id&gt;.json for each document, then out/duplicates.json over every document that has an output,
 * and exits non-zero if any document failed.
 */
@Component
@ConditionalOnExpression("'${mode:server}' != 'server'")
public class PipelineCommand implements ApplicationRunner, ExitCodeGenerator {

    public static final String MODE_EXTRACT = "extract";
    public static final String MODE_REPLAY = "replay";

    private static final Logger log = LoggerFactory.getLogger(PipelineCommand.class);

    private final AppProperties properties;
    private final CatalogLoader catalogLoader;
    private final ExtractionPipeline pipeline;
    private final LlmClientFactory llmFactory;
    private final ObjectMapper mapper;
    private final DuplicateService duplicates;
    private int exitCode;

    public PipelineCommand(AppProperties properties, CatalogLoader catalogLoader, ExtractionPipeline pipeline,
                           LlmClientFactory llmFactory, ObjectMapper mapper, DuplicateService duplicates) {
        this.properties = properties;
        this.catalogLoader = catalogLoader;
        this.pipeline = pipeline;
        this.llmFactory = llmFactory;
        this.mapper = mapper;
        this.duplicates = duplicates;
    }

    @Override
    public void run(ApplicationArguments args) {
        String mode = single(args, "mode");
        LlmClient llm = switch (mode) {
            case MODE_EXTRACT -> llmFactory.live();
            case MODE_REPLAY -> llmFactory.replay();
            default -> throw new IllegalArgumentException("--mode must be " + MODE_EXTRACT + ", " + MODE_REPLAY + " or server, not '" + mode + "'");
        };

        Catalog catalog = catalogLoader.load(properties.catalog());
        DocumentFolder folder = new DocumentFolder(properties.documents());
        OutputStore out = new OutputStore(properties.out(), mapper);
        List<String> ids = args.containsOption("only")
                ? Arrays.stream(single(args, "only").split(",")).map(String::strip).toList()
                : folder.ids();

        log.info("{} mode: catalog {} ({} fields), {} document(s) from {}", mode, catalog.version(),
                catalog.fields().size(), ids.size(), properties.documents());

        List<String> failed = new ArrayList<>();
        for (String id : ids) {
            try {
                SourceDocument doc = folder.find(id)
                        .orElseThrow(() -> new IllegalArgumentException("No document " + id + " in " + properties.documents()));
                ExtractionOutput output = pipeline.process(catalog, doc, llm);
                out.write(output);
                log.info("{}: {} case(s), {} extracted field(s), flags {}", id, output.cases().size(), extractedCount(output), output.flags());
            } catch (RuntimeException e) {
                failed.add(id);
                log.error("{}: FAILED: {}", id, e.getMessage());
            }
        }
        log.info("Duplicates: {} group(s) written to {}", duplicates.file().path("groups").size(), duplicates.write());
        if (!failed.isEmpty()) {
            log.error("{} of {} document(s) failed: {}", failed.size(), ids.size(), failed);
            exitCode = 1;
        }
    }

    private static long extractedCount(ExtractionOutput output) {
        return output.cases().stream()
                .flatMap(c -> c.fields().values().stream())
                .filter(f -> f.status() == FieldStatus.EXTRACTED)
                .count();
    }

    private static String single(ApplicationArguments args, String name) {
        List<String> values = args.getOptionValues(name);
        if (values == null || values.size() != 1) {
            throw new IllegalArgumentException("Expected exactly one --" + name + "=...");
        }
        return values.get(0);
    }

    @Override
    public int getExitCode() {
        return exitCode;
    }
}
