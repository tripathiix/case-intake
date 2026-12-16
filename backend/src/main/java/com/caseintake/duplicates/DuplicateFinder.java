package com.caseintake.duplicates;

import com.caseintake.catalog.Catalog;
import com.caseintake.extraction.model.FieldStatus;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Finds documents that describe the same case, by comparing extracted values field by field.
 * <p>
 * Generic over the catalog: every field both cases extracted is compared, and a pair is a duplicate only when
 * enough fields were comparable and most of them agree. Two different patients who share a drug and a reaction
 * agree on a few fields and disagree on the identifying ones (initials, dates, place), so they stay below the
 * threshold. Unknown and conflict fields are not evidence either way.
 */
@Component
public class DuplicateFinder {

    /** Fewer comparable fields than this is not enough evidence. */
    static final int MIN_COMPARED = 6;
    /** Share of compared fields that must agree. */
    static final double MIN_AGREEMENT = 0.75;
    /** At or above this share the group is reported with high confidence. */
    static final double HIGH_AGREEMENT = 0.9;
    /** Two lists agree when they share at least this share of their combined items. */
    static final double LIST_OVERLAP = 0.5;

    public enum Match { SAME, DIFFERENT, NOT_COMPARABLE }

    public record FieldComparison(String fieldId, String label, JsonNode left, JsonNode right, Match match) {}

    public record Pair(String leftDocument, int leftCase, String rightDocument, int rightCase,
                       int compared, int agreed, List<FieldComparison> fields) {
        public double agreement() {
            return compared == 0 ? 0 : (double) agreed / compared;
        }
    }

    public record Group(List<String> documentIds, String confidence, String reason) {}

    /** Compares two cases, field by field, in catalog order. */
    public Pair compare(Catalog catalog, String leftDoc, int leftCase, JsonNode left, String rightDoc, int rightCase, JsonNode right) {
        List<FieldComparison> fields = new ArrayList<>();
        int compared = 0, agreed = 0;
        for (Catalog.FieldDefinition f : catalog.fields()) {
            JsonNode a = left.path("fields").path(f.id());
            JsonNode b = right.path("fields").path(f.id());
            Match match = !(isExtracted(a) && isExtracted(b)) ? Match.NOT_COMPARABLE
                    : sameValue(f, a.get("value"), b.get("value")) ? Match.SAME : Match.DIFFERENT;
            if (match != Match.NOT_COMPARABLE) {
                compared++;
                if (match == Match.SAME) {
                    agreed++;
                }
            }
            fields.add(new FieldComparison(f.id(), f.label(), a, b, match));
        }
        return new Pair(leftDoc, leftCase, rightDoc, rightCase, compared, agreed, fields);
    }

    private static boolean isExtracted(JsonNode field) {
        return FieldStatus.fromJson(field.path("status").asText()).orElse(FieldStatus.UNKNOWN) == FieldStatus.EXTRACTED;
    }

    public boolean isDuplicate(Pair pair) {
        return pair.compared() >= MIN_COMPARED && pair.agreement() >= MIN_AGREEMENT;
    }

    /** The best-matching case pair for every pair of documents that are duplicates, as schema groups. */
    public List<Group> groups(Catalog catalog, Map<String, JsonNode> outputs) {
        List<Pair> duplicates = duplicatePairs(catalog, outputs);
        List<Group> groups = new ArrayList<>();
        for (Pair p : duplicates) {
            List<String> differ = p.fields().stream().filter(c -> c.match() == Match.DIFFERENT).map(FieldComparison::label).toList();
            String reason = p.agreed() + " of " + p.compared() + " comparable fields agree"
                    + (differ.isEmpty() ? "" : "; differ: " + String.join(", ", differ));
            groups.add(new Group(List.of(p.leftDocument(), p.rightDocument()),
                    p.agreement() >= HIGH_AGREEMENT ? "high" : "medium", reason));
        }
        return groups;
    }

    /** For each pair of documents, its best case pair, kept only when it is a duplicate. Sorted by document ids. */
    public List<Pair> duplicatePairs(Catalog catalog, Map<String, JsonNode> outputs) {
        List<String> ids = outputs.keySet().stream().sorted().toList();
        List<Pair> result = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++) {
            for (int j = i + 1; j < ids.size(); j++) {
                Pair best = bestPair(catalog, ids.get(i), outputs.get(ids.get(i)), ids.get(j), outputs.get(ids.get(j)));
                if (best != null && isDuplicate(best)) {
                    result.add(best);
                }
            }
        }
        return result;
    }

    private Pair bestPair(Catalog catalog, String leftId, JsonNode left, String rightId, JsonNode right) {
        Pair best = null;
        JsonNode lc = left.path("cases"), rc = right.path("cases");
        for (int a = 0; a < lc.size(); a++) {
            for (int b = 0; b < rc.size(); b++) {
                Pair p = compare(catalog, leftId, a, lc.get(a), rightId, b, rc.get(b));
                Comparator<Pair> order = Comparator.comparingDouble(Pair::agreement).thenComparingInt(Pair::compared);
                if (best == null || order.compare(p, best) > 0) {
                    best = p;
                }
            }
        }
        return best;
    }

    static boolean sameValue(Catalog.FieldDefinition field, JsonNode a, JsonNode b) {
        if (a == null || b == null) {
            return false;
        }
        if (a.isNumber() && b.isNumber()) {
            return a.decimalValue().compareTo(b.decimalValue()) == 0;
        }
        if (a.isArray() && b.isArray()) {
            Set<String> x = items(a), y = items(b);
            if (x.isEmpty() || y.isEmpty()) {
                return x.equals(y);
            }
            Set<String> union = new HashSet<>(x);
            union.addAll(y);
            long shared = x.stream().filter(y::contains).count();
            return (double) shared / union.size() >= LIST_OVERLAP;
        }
        return normalise(a.asText()).equals(normalise(b.asText()));
    }

    private static Set<String> items(JsonNode array) {
        Set<String> out = new HashSet<>();
        array.forEach(n -> out.add(normalise(n.asText())));
        return out;
    }

    private static String normalise(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[\\s\\-]+", " ").strip();
    }
}
