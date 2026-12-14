package com.caseintake.llm;

/** One model request: the instructions, and the document to read. */
public record LlmRequest(String documentId, String systemPrompt, String userPrompt) {}
