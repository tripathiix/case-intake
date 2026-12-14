package com.caseintake.documents;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A short title for a document: its subject line if it has one, otherwise its first non-empty line. */
final class DocumentTitles {

    private static final Pattern SUBJECT = Pattern.compile("(?im)^\\s*(?:subject|re)\\s*:\\s*(.+)$");
    private static final int MAX_LENGTH = 120;

    private DocumentTitles() {}

    static String titleOf(String text) {
        Matcher m = SUBJECT.matcher(text);
        String title = m.find() ? m.group(1) : text.strip().lines().findFirst().orElse("");
        title = title.strip();
        return title.length() > MAX_LENGTH ? title.substring(0, MAX_LENGTH - 1) + "…" : title;
    }
}
