package com.caseintake.llm;

/** A language model. Implementations: a live provider, or replay from recorded fixtures. */
public interface LlmClient {

    LlmReply complete(LlmRequest request);
}
