package com.caseintake.extraction;

import com.caseintake.catalog.Catalog;
import com.caseintake.documents.SourceDocument;
import com.caseintake.extraction.model.ExtractionOutput;
import com.caseintake.extraction.model.ExtractionOutput.CaseResult;
import com.caseintake.llm.LlmClient;
import com.caseintake.llm.LlmReply;
import com.caseintake.llm.LlmRequest;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * One document in, one output out: prompt from the catalog, model call, parse, then field-by-field checks.
 * The same code runs live and in replay; only the {@link LlmClient} differs, so replay reproduces live output.
 */
@Component
public class ExtractionPipeline {

    static final String FLAG_UNSUPPORTED = "unsupported_format";
    static final String FLAG_MULTIPLE_PATIENTS = "multiple_patients";

    private final PromptBuilder prompts;
    private final ModelReplyParser parser;
    private final CaseAssembler assembler;

    public ExtractionPipeline(PromptBuilder prompts, ModelReplyParser parser, CaseAssembler assembler) {
        this.prompts = prompts;
        this.parser = parser;
        this.assembler = assembler;
    }

    public ExtractionOutput process(Catalog catalog, SourceDocument document, LlmClient llm) {
        if (document.text().isEmpty()) {
            return new ExtractionOutput(document.id(), catalog.version(), null,
                    List.of(FLAG_UNSUPPORTED, "No text layer: " + document.unsupportedReason()), List.of());
        }
        String text = document.text().get();
        LlmRequest request = prompts.build(catalog, document.id(), text);
        LlmReply reply = llm.complete(request);
        ModelReply parsed = parser.parse(reply.text());
        List<CaseResult> cases = assembler.assemble(catalog, document.id(), text, parsed);

        List<String> flags = new ArrayList<>(parsed.flags());
        if (cases.size() > 1 && !flags.contains(FLAG_MULTIPLE_PATIENTS)) {
            flags.add(FLAG_MULTIPLE_PATIENTS);
        }
        return new ExtractionOutput(document.id(), catalog.version(), reply.modelId(), List.copyOf(flags), cases);
    }
}
