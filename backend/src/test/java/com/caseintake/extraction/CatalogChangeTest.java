package com.caseintake.extraction;

import com.caseintake.catalog.Catalog;
import com.caseintake.catalog.CatalogLoader;
import com.caseintake.catalog.ValueValidator;
import com.caseintake.documents.SourceDocument;
import com.caseintake.extraction.model.ExtractionOutput;
import com.caseintake.extraction.model.FieldResult;
import com.caseintake.extraction.model.FieldStatus;
import com.caseintake.llm.LlmReply;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The follow-up session changes the catalog live. These tests make the same kind of change in memory and check
 * that the prompt and the output follow it, with no field id written in the code.
 */
class CatalogChangeTest {

    private static final Path CATALOG = Path.of("../catalog/field_catalog.json");
    private static final String DOC = "Mrs A.B., 40, developed a rash on 2 May 2026 after taking cefalexin. Weight 70 kg.";

    private final ObjectMapper mapper = new ObjectMapper();
    private final CatalogLoader loader = new CatalogLoader(mapper);
    private final PromptBuilder prompts = new PromptBuilder();
    private final CaseAssembler assembler = new CaseAssembler(new ValueValidator(), new QuoteLocator());
    private final ExtractionPipeline pipeline = new ExtractionPipeline(prompts, new ModelReplyParser(mapper), assembler);

    private Catalog withNewField() throws Exception {
        ObjectNode root = (ObjectNode) mapper.readTree(CATALOG.toFile());
        ObjectNode added = ((ArrayNode) root.get("fields")).addObject();
        added.put("id", "patient_weight_kg");
        added.put("label", "Weight (kg)");
        added.put("section", root.get("sections").get(0).get("id").asText());
        added.put("type", "number");
        added.putObject("validation").put("min", 0).put("max", 400);
        added.put("guidance", "Body weight in kilograms.");
        return loader.parse(root, "test catalog");
    }

    @Test
    void aNewCatalogFieldReachesThePrompt() throws Exception {
        String system = prompts.build(withNewField(), "T1", DOC).systemPrompt();
        assertThat(system).contains("`patient_weight_kg` (Weight (kg)). Type: number.").contains("Maximum 400.");
    }

    @Test
    void aRecordingWithoutTheNewFieldReportsItUnknownWithANote() throws Exception {
        Catalog catalog = withNewField();
        String recorded = "{\"flags\":[],\"cases\":[{\"label\":\"Mrs A.B.\",\"fields\":{"
                + "\"patient_initials\":{\"status\":\"extracted\",\"value\":\"AB\",\"confidence\":\"high\",\"quotes\":[\"Mrs A.B.\"]}}}]}";
        ExtractionOutput out = pipeline.process(catalog, SourceDocument.readable("T1", DOC),
                request -> new LlmReply("test", "recorded", recorded, null, null));

        assertThat(out.cases()).hasSize(1);
        assertThat(out.cases().get(0).fields()).hasSize(catalog.fields().size());
        FieldResult weight = out.cases().get(0).fields().get("patient_weight_kg");
        assertThat(weight.status()).isEqualTo(FieldStatus.UNKNOWN);
        assertThat(weight.note()).isEqualTo(CaseAssembler.NOTE_NOT_COVERED);
        assertThat(out.cases().get(0).fields().get("patient_initials").status()).isEqualTo(FieldStatus.EXTRACTED);
    }

    @Test
    void aRecordedValueThatFailsAChangedRuleBecomesUnknownWithTheReason() throws Exception {
        ObjectNode root = (ObjectNode) mapper.readTree(CATALOG.toFile());
        for (var f : root.get("fields")) {
            if (f.get("type").asText().equals("integer")) {
                ((ObjectNode) f).putObject("validation").put("min", 0).put("max", 30);
                break;
            }
        }
        Catalog catalog = loader.parse(root, "tightened catalog");
        Catalog.FieldDefinition integerField = catalog.fields().stream()
                .filter(f -> f.type().catalogName().equals("integer")).findFirst().orElseThrow();

        ObjectNode answer = mapper.createObjectNode().put("status", "extracted").put("value", 40).put("confidence", "high");
        answer.putArray("quotes").add("40");
        FieldResult result = assembler.field(catalog, integerField, "Age 40 years", answer);

        assertThat(result.status()).isEqualTo(FieldStatus.UNKNOWN);
        assertThat(result.note()).contains("rejected by the catalog").contains("maximum 30");
    }

    @Test
    void aValueWhoseQuoteIsNotInTheDocumentIsNotExtracted() throws Exception {
        Catalog catalog = loader.load(CATALOG);
        Catalog.FieldDefinition stringField = catalog.fields().stream()
                .filter(f -> f.type().catalogName().equals("string") && f.validation().pattern() == null)
                .findFirst().orElseThrow();
        ObjectNode answer = mapper.createObjectNode().put("status", "extracted").put("value", "cefalexin").put("confidence", "high");
        answer.putArray("quotes").add("cephalexin 500 mg");

        FieldResult result = assembler.field(catalog, stringField, DOC, answer);

        assertThat(result.status()).isEqualTo(FieldStatus.UNKNOWN);
        assertThat(result.note()).contains("no quote found");
    }
}
