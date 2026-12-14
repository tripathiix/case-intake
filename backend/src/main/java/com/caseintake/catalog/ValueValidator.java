package com.caseintake.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Checks a model value against its catalog definition and normalises its JSON shape
 * (for example "54" or 54.0 for an integer field becomes 54). Rules come only from the catalog.
 */
@Component
public class ValueValidator {

    private static final Pattern ISO_DATE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    private static final JsonNodeFactory JSON = JsonNodeFactory.instance;

    /** Either a normalised value or the reason it was rejected. */
    public record Result(JsonNode value, String rejection) {
        static Result ok(JsonNode value) {
            return new Result(value, null);
        }

        static Result rejected(String reason) {
            return new Result(null, reason);
        }

        public boolean isValid() {
            return rejection == null;
        }
    }

    public Result validate(Catalog.FieldDefinition field, JsonNode value) {
        if (value == null || value.isNull() || value.isMissingNode()) {
            return Result.rejected("no value");
        }
        return switch (field.type()) {
            case STRING -> string(field, value);
            case INTEGER -> number(field, value, true);
            case NUMBER -> number(field, value, false);
            case DATE -> date(value);
            case CODED -> coded(field, value);
            case CODED_MULTI -> codedMulti(field, value);
            case STRING_LIST -> stringList(value);
        };
    }

    private Result string(Catalog.FieldDefinition field, JsonNode value) {
        if (!value.isTextual()) {
            return Result.rejected("text expected, got " + value);
        }
        String s = value.asText().trim();
        if (s.isEmpty()) {
            return Result.rejected("empty text");
        }
        String pattern = field.validation().pattern();
        if (pattern != null && !Pattern.compile(pattern).matcher(s).find()) {
            return Result.rejected("'" + s + "' does not match pattern " + pattern);
        }
        return Result.ok(JSON.textNode(s));
    }

    private Result number(Catalog.FieldDefinition field, JsonNode value, boolean integer) {
        BigDecimal n;
        if (value.isNumber()) {
            n = value.decimalValue();
        } else if (value.isTextual()) {
            try {
                n = new BigDecimal(value.asText().trim());
            } catch (NumberFormatException e) {
                return Result.rejected("number expected, got '" + value.asText() + "'");
            }
        } else {
            return Result.rejected("number expected, got " + value);
        }
        if (integer && n.stripTrailingZeros().scale() > 0) {
            return Result.rejected("whole number expected, got " + n.toPlainString());
        }
        Catalog.Validation v = field.validation();
        if (v.min() != null && n.doubleValue() < v.min()) {
            return Result.rejected(n.toPlainString() + " is below the minimum " + v.min());
        }
        if (v.max() != null && n.doubleValue() > v.max()) {
            return Result.rejected(n.toPlainString() + " is above the maximum " + v.max());
        }
        return Result.ok(integer ? JSON.numberNode(n.intValueExact()) : numberNode(n));
    }

    private static JsonNode numberNode(BigDecimal n) {
        BigDecimal stripped = n.stripTrailingZeros();
        if (stripped.scale() <= 0) {
            return JSON.numberNode(stripped.longValueExact());
        }
        return JSON.numberNode(stripped.doubleValue());
    }

    private Result date(JsonNode value) {
        if (!value.isTextual() || !ISO_DATE.matcher(value.asText().trim()).matches()) {
            return Result.rejected("ISO date YYYY-MM-DD expected, got " + value);
        }
        String s = value.asText().trim();
        try {
            LocalDate.parse(s);
        } catch (DateTimeParseException e) {
            return Result.rejected("'" + s + "' is not a calendar date");
        }
        return Result.ok(JSON.textNode(s));
    }

    private Result coded(Catalog.FieldDefinition field, JsonNode value) {
        if (!value.isTextual() || !field.hasOption(value.asText().trim())) {
            return Result.rejected(value + " is not one of the catalog options");
        }
        return Result.ok(JSON.textNode(value.asText().trim()));
    }

    private Result codedMulti(Catalog.FieldDefinition field, JsonNode value) {
        if (!value.isArray() || value.isEmpty()) {
            return Result.rejected("non-empty list of option codes expected, got " + value);
        }
        Set<String> codes = new LinkedHashSet<>();
        for (JsonNode item : value) {
            if (!item.isTextual() || !field.hasOption(item.asText().trim())) {
                return Result.rejected(item + " is not one of the catalog options");
            }
            codes.add(item.asText().trim());
        }
        ArrayNode out = JSON.arrayNode();
        codes.forEach(out::add);
        return Result.ok(out);
    }

    private Result stringList(JsonNode value) {
        if (!value.isArray()) {
            return Result.rejected("list of text expected, got " + value);
        }
        Set<String> items = new LinkedHashSet<>();
        for (JsonNode item : value) {
            if (!item.isTextual() || item.asText().isBlank()) {
                return Result.rejected("list item " + item + " is not text");
            }
            items.add(item.asText().trim());
        }
        ArrayNode out = JSON.arrayNode();
        items.forEach(out::add);
        return Result.ok(out);
    }
}
