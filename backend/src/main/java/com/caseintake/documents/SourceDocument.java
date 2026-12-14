package com.caseintake.documents;

import java.util.Optional;

/**
 * A source document. {@code text} is the .txt content, byte for byte, which all offsets refer to.
 * It is empty when only a format the pipeline cannot read exists (for example an image-only PDF).
 */
public record SourceDocument(String id, Optional<String> text, String unsupportedReason) {

    public static SourceDocument readable(String id, String text) {
        return new SourceDocument(id, Optional.of(text), null);
    }

    public static SourceDocument unsupported(String id, String reason) {
        return new SourceDocument(id, Optional.empty(), reason);
    }

    /** The subject line or first heading, for lists. */
    public String title() {
        return text.map(DocumentTitles::titleOf).orElse(id);
    }
}
