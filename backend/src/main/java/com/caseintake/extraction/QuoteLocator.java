package com.caseintake.extraction;

import com.caseintake.extraction.model.Provenance;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Finds a model's quote in the document and returns its exact position.
 * <p>
 * The model is asked only for the quote text, never for offsets: models count characters badly.
 * Matching ignores case and runs of whitespace (as the checker does), and treats typographic dashes and
 * apostrophes as their plain forms. The returned quote is the document's own text at that span.
 * Offsets are Unicode code points, as the schema requires (Java strings index UTF-16 units).
 */
@Component
public class QuoteLocator {

    /** The checker rejects quotes shorter than this once normalised. */
    static final int MIN_QUOTE_LENGTH = 3;
    private static final Pattern ELLIPSIS = Pattern.compile("\\.\\.\\.|…");

    public Optional<Provenance> locate(String document, String quote) {
        if (quote == null) {
            return Optional.empty();
        }
        Normalized doc = Normalized.of(document);
        String needle = Normalized.of(quote.strip()).text;
        if (needle.length() < MIN_QUOTE_LENGTH) {
            return Optional.empty();
        }
        int at = doc.text.indexOf(needle);
        if (at < 0) {
            return Optional.empty();
        }
        int startUtf16 = doc.origin[at];
        int endUtf16 = doc.origin[at + needle.length() - 1] + 1;
        return Optional.of(new Provenance(
                document.substring(startUtf16, endUtf16),
                document.codePointCount(0, startUtf16),
                document.codePointCount(0, endUtf16)));
    }

    /**
     * Locates every quote. A quote the model shortened with an ellipsis is located piece by piece.
     * Quotes that cannot be found are reported in {@code missing}, never silently dropped.
     */
    public Located locateAll(String document, List<String> quotes) {
        List<Provenance> found = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (String quote : quotes) {
            Optional<Provenance> whole = locate(document, quote);
            if (whole.isPresent()) {
                addOnce(found, whole.get());
                continue;
            }
            List<Provenance> pieces = new ArrayList<>();
            boolean allPiecesFound = true;
            for (String piece : ELLIPSIS.split(quote)) {
                if (piece.strip().length() < MIN_QUOTE_LENGTH) {
                    continue;
                }
                Optional<Provenance> p = locate(document, piece);
                if (p.isEmpty()) {
                    allPiecesFound = false;
                    break;
                }
                pieces.add(p.get());
            }
            if (allPiecesFound && !pieces.isEmpty()) {
                pieces.forEach(p -> addOnce(found, p));
            } else {
                missing.add(quote);
            }
        }
        return new Located(found, missing);
    }

    private static void addOnce(List<Provenance> list, Provenance p) {
        if (!list.contains(p)) {
            list.add(p);
        }
    }

    public record Located(List<Provenance> found, List<String> missing) {}

    /** Lower-cased text with whitespace runs collapsed, plus the UTF-16 index in the original of each character. */
    private record Normalized(String text, int[] origin) {
        static Normalized of(String s) {
            StringBuilder out = new StringBuilder(s.length());
            int[] origin = new int[s.length()];
            boolean lastWasSpace = false;
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                if (Character.isWhitespace(c) || Character.isSpaceChar(c)) {
                    if (lastWasSpace) {
                        continue;
                    }
                    origin[out.length()] = i;
                    out.append(' ');
                    lastWasSpace = true;
                    continue;
                }
                lastWasSpace = false;
                origin[out.length()] = i;
                out.append(fold(c));
            }
            return new Normalized(out.toString(), origin);
        }

        private static char fold(char c) {
            return switch (c) {
                case '–', '—', '−' -> '-';
                case '‘', '’' -> '\'';
                case '“', '”' -> '"';
                default -> Character.toLowerCase(c);
            };
        }
    }
}
