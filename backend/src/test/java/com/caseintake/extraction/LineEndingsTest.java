package com.caseintake.extraction;

import com.caseintake.json.JsonFiles;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Written JSON uses "\n" on every platform, so replay on Windows reproduces the committed files byte for byte. */
class LineEndingsTest {

    @Test
    void prettyJsonNeverContainsCarriageReturns() throws Exception {
        String json = JsonFiles.prettyMapper(new ObjectMapper()).writeValueAsString(Map.of("a", Map.of("b", 1)));
        assertThat(json).contains("\n").doesNotContain("\r");
    }
}
