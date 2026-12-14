package com.caseintake.extraction.model;

/** Where a value comes from: the document's own text, and its code-point span [start, end). */
public record Provenance(String quote, int start, int end) {}
