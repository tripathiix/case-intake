package com.caseintake.extraction;

import com.caseintake.catalog.Catalog;
import com.caseintake.catalog.CatalogLoader;
import com.caseintake.catalog.ValueValidator;
import com.caseintake.documents.DocumentFolder;
import com.caseintake.extraction.model.ExtractionOutput;
import com.caseintake.llm.FixtureStore;
import com.caseintake.llm.ReplayLlmClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** Replaying the committed fixtures gives exactly the committed out/ files. This is what replay.sh promises. */
class ReplayReproducesOutputTest {

    private static final Path ROOT = Path.of("..");

    private final ObjectMapper mapper = new ObjectMapper();

    @TestFactory
    Stream<DynamicTest> everyCommittedOutputIsReproducedFromItsFixture() throws IOException {
        Catalog catalog = new CatalogLoader(mapper).load(ROOT.resolve("catalog/field_catalog.json"));
        ExtractionPipeline pipeline = new ExtractionPipeline(new PromptBuilder(), new ModelReplyParser(mapper),
                new CaseAssembler(new ValueValidator(), new QuoteLocator()));
        ReplayLlmClient replay = new ReplayLlmClient(new FixtureStore(ROOT.resolve("fixtures"), mapper));
        DocumentFolder documents = new DocumentFolder(ROOT.resolve("documents"));

        Path out = ROOT.resolve("out");
        if (!Files.isDirectory(out)) {
            return Stream.empty();
        }
        return Files.list(out)
                .filter(p -> p.getFileName().toString().endsWith(".json"))
                .filter(p -> !p.getFileName().toString().equals("duplicates.json"))
                .sorted()
                .map(committed -> {
                    String id = committed.getFileName().toString().replace(".json", "");
                    return DynamicTest.dynamicTest(id, () -> {
                        ExtractionOutput replayed = pipeline.process(catalog, documents.find(id).orElseThrow(), replay);
                        JsonNode expected = mapper.readTree(committed.toFile());
                        JsonNode actual = mapper.readTree(mapper.writeValueAsString(replayed));
                        assertThat(actual).isEqualTo(expected);
                    });
                });
    }
}
