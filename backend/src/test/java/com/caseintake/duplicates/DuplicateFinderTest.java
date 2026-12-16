package com.caseintake.duplicates;

import com.caseintake.catalog.Catalog;
import com.caseintake.catalog.CatalogLoader;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.IntFunction;

import static org.assertj.core.api.Assertions.assertThat;

/** Built over the real catalog's fields, without naming any of them: the finder must be catalog-driven. */
class DuplicateFinderTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final Catalog catalog = new CatalogLoader(mapper).load(Path.of("../catalog/field_catalog.json"));
    private final DuplicateFinder finder = new DuplicateFinder();

    /** One output with one case; field i gets the value the function gives, or is unknown when it gives null. */
    private JsonNode output(IntFunction<String> valueOf) {
        ObjectNode root = mapper.createObjectNode();
        ObjectNode fields = root.putArray("cases").addObject().put("case_index", 0).putObject("fields");
        List<Catalog.FieldDefinition> all = catalog.fields();
        for (int i = 0; i < all.size(); i++) {
            String v = valueOf.apply(i);
            ObjectNode f = fields.putObject(all.get(i).id());
            if (v == null) {
                f.put("status", "unknown");
            } else {
                f.put("status", "extracted").put("value", v);
            }
        }
        return root;
    }

    @Test
    void theSameCaseToldTwiceIsADuplicateEvenWithOneDifferenceAndSomeGaps() {
        JsonNode first = output(i -> "v" + i);
        JsonNode second = output(i -> i == 0 ? "other" : i == 1 ? null : "V" + i); // case and gap tolerant
        Map<String, JsonNode> outputs = new TreeMap<>(Map.of("A", first, "B", second));

        List<DuplicateFinder.Group> groups = finder.groups(catalog, outputs);

        assertThat(groups).hasSize(1);
        assertThat(groups.get(0).documentIds()).containsExactly("A", "B");
        assertThat(groups.get(0).reason()).contains("differ: " + catalog.fields().get(0).label());
    }

    @Test
    void documentsThatOnlyShareADrugAndAReactionAreNotDuplicates() {
        JsonNode first = output(i -> "v" + i);
        JsonNode second = output(i -> i < 2 ? "v" + i : "w" + i); // two shared values, the rest differ

        assertThat(finder.groups(catalog, Map.of("A", first, "B", second))).isEmpty();
    }

    @Test
    void tooFewComparableFieldsIsNotEnoughEvidence() {
        JsonNode first = output(i -> i < DuplicateFinder.MIN_COMPARED - 1 ? "v" + i : null);
        JsonNode second = output(i -> i < DuplicateFinder.MIN_COMPARED - 1 ? "v" + i : null);

        assertThat(finder.groups(catalog, Map.of("A", first, "B", second))).isEmpty();
    }

    @Test
    void listsAgreeWhenTheyMostlyOverlap() {
        Catalog.FieldDefinition any = catalog.fields().get(0);
        assertThat(DuplicateFinder.sameValue(any, mapper.valueToTree(List.of("nausea", "Dizziness")),
                mapper.valueToTree(List.of("dizziness", "nausea", "weakness")))).isTrue();
        assertThat(DuplicateFinder.sameValue(any, mapper.valueToTree(List.of("rash")),
                mapper.valueToTree(List.of("nausea", "dizziness")))).isFalse();
    }
}
