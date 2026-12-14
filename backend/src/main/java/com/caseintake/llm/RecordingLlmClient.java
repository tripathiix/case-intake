package com.caseintake.llm;

/** Wraps a live client and records every exchange to the fixture store. */
public class RecordingLlmClient implements LlmClient {

    private final LlmClient delegate;
    private final FixtureStore fixtures;

    public RecordingLlmClient(LlmClient delegate, FixtureStore fixtures) {
        this.delegate = delegate;
        this.fixtures = fixtures;
    }

    @Override
    public LlmReply complete(LlmRequest request) {
        LlmReply reply = delegate.complete(request);
        fixtures.save(request, reply);
        return reply;
    }
}
