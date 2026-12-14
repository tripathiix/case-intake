package com.caseintake.llm;

/** Answers from recorded fixtures only. No network, no key. A document without a recording is an error. */
public class ReplayLlmClient implements LlmClient {

    private final FixtureStore fixtures;

    public ReplayLlmClient(FixtureStore fixtures) {
        this.fixtures = fixtures;
    }

    @Override
    public LlmReply complete(LlmRequest request) {
        return fixtures.load(request.documentId())
                .orElseThrow(() -> new LlmException("No recording for " + request.documentId()
                        + " at " + fixtures.pathFor(request.documentId()) + "; run the pipeline in extract mode first."));
    }
}
