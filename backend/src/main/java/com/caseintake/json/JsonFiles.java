package com.caseintake.json;

import com.fasterxml.jackson.core.util.DefaultIndenter;
import com.fasterxml.jackson.core.util.DefaultPrettyPrinter;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

/** How every JSON file this app writes is formatted. */
public final class JsonFiles {

    private JsonFiles() {
    }

    /**
     * Indented, always with "\n" line endings. Jackson's default uses the platform's line ending, so files written
     * on Windows would differ from the committed ones in line endings only, and replay would look like a change.
     */
    public static ObjectMapper prettyMapper(ObjectMapper mapper) {
        ObjectMapper copy = mapper.copy();
        copy.setDefaultPrettyPrinter(new DefaultPrettyPrinter().withObjectIndenter(new DefaultIndenter("  ", "\n")));
        return copy.enable(SerializationFeature.INDENT_OUTPUT);
    }
}
