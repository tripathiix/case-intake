package com.caseintake.catalog;

import java.util.Arrays;

/** The value types a catalog field can have. The catalog names them; this enum is the closed set the code understands. */
public enum FieldType {
    STRING("string"),
    INTEGER("integer"),
    NUMBER("number"),
    DATE("date"),
    CODED("coded"),
    CODED_MULTI("coded_multi"),
    STRING_LIST("string_list");

    private final String catalogName;

    FieldType(String catalogName) {
        this.catalogName = catalogName;
    }

    public String catalogName() {
        return catalogName;
    }

    public boolean hasOptions() {
        return this == CODED || this == CODED_MULTI;
    }

    public boolean isList() {
        return this == CODED_MULTI || this == STRING_LIST;
    }

    public static FieldType fromCatalog(String name) {
        return Arrays.stream(values())
                .filter(t -> t.catalogName.equals(name))
                .findFirst()
                .orElseThrow(() -> new CatalogException("Unsupported field type in catalog: '" + name + "'"));
    }
}
