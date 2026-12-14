package com.caseintake.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ValueValidatorTest {

    private final ValueValidator validator = new ValueValidator();
    private final ObjectMapper json = new ObjectMapper();

    private static Catalog.FieldDefinition field(FieldType type, Catalog.Validation validation, String... codes) {
        List<Catalog.Option> options = java.util.Arrays.stream(codes).map(c -> new Catalog.Option(c, c)).toList();
        return new Catalog.FieldDefinition("any_field", "Any", "s", type, options, validation, "");
    }

    private JsonNode node(String s) throws Exception {
        return json.readTree(s);
    }

    @Test
    void integerAcceptsWholeNumbersInRangeAndNormalisesThem() throws Exception {
        Catalog.FieldDefinition f = field(FieldType.INTEGER, new Catalog.Validation(null, 0.0, 120.0));
        assertThat(validator.validate(f, node("54.0")).value().asInt()).isEqualTo(54);
        assertThat(validator.validate(f, node("\"54\"")).value().isInt()).isTrue();
        assertThat(validator.validate(f, node("54.5")).isValid()).isFalse();
        assertThat(validator.validate(f, node("121")).rejection()).contains("maximum");
        assertThat(validator.validate(f, node("-1")).rejection()).contains("minimum");
    }

    @Test
    void numberKeepsDecimals() throws Exception {
        Catalog.FieldDefinition f = field(FieldType.NUMBER, new Catalog.Validation(null, 0.0, null));
        assertThat(validator.validate(f, node("0.25")).value().asDouble()).isEqualTo(0.25);
        assertThat(validator.validate(f, node("500")).value().asInt()).isEqualTo(500);
    }

    @Test
    void stringChecksThePattern() throws Exception {
        Catalog.FieldDefinition f = field(FieldType.STRING, new Catalog.Validation("^[A-Z]{1,4}$", null, null));
        assertThat(validator.validate(f, node("\"MK\"")).isValid()).isTrue();
        assertThat(validator.validate(f, node("\"M.K.\"")).isValid()).isFalse();
    }

    @Test
    void dateMustBeARealIsoDate() throws Exception {
        Catalog.FieldDefinition f = field(FieldType.DATE, Catalog.Validation.NONE);
        assertThat(validator.validate(f, node("\"2026-03-04\"")).isValid()).isTrue();
        assertThat(validator.validate(f, node("\"04/03/2026\"")).isValid()).isFalse();
        assertThat(validator.validate(f, node("\"2026-02-30\"")).isValid()).isFalse();
    }

    @Test
    void codedValuesMustBeCatalogOptions() throws Exception {
        Catalog.FieldDefinition coded = field(FieldType.CODED, Catalog.Validation.NONE, "male", "female");
        assertThat(validator.validate(coded, node("\"female\"")).isValid()).isTrue();
        assertThat(validator.validate(coded, node("\"woman\"")).isValid()).isFalse();

        Catalog.FieldDefinition multi = field(FieldType.CODED_MULTI, Catalog.Validation.NONE, "a", "b");
        assertThat(validator.validate(multi, node("[\"a\",\"b\",\"a\"]")).value()).hasSize(2);
        assertThat(validator.validate(multi, node("[]")).isValid()).isFalse();
        assertThat(validator.validate(multi, node("[\"c\"]")).isValid()).isFalse();
    }

    @Test
    void stringListAllowsAnEmptyList() throws Exception {
        Catalog.FieldDefinition f = field(FieldType.STRING_LIST, Catalog.Validation.NONE);
        assertThat(validator.validate(f, node("[]")).isValid()).isTrue();
        assertThat(validator.validate(f, node("[\"rash\", 3]")).isValid()).isFalse();
        assertThat(validator.validate(f, node("null")).isValid()).isFalse();
    }
}
