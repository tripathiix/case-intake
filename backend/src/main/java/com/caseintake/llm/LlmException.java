package com.caseintake.llm;

/** A model call failed for good: after retries, or for a reason a retry cannot fix. */
public class LlmException extends RuntimeException {
    public LlmException(String message) {
        super(message);
    }

    public LlmException(String message, Throwable cause) {
        super(message, cause);
    }
}
