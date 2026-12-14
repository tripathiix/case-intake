package com.caseintake.extraction;

import com.caseintake.extraction.model.Provenance;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class QuoteLocatorTest {

    private final QuoteLocator locator = new QuoteLocator();

    @Test
    void findsExactQuoteWithItsSpan() {
        String doc = "Patient: Mrs M.K., a 54-year-old woman.";
        Provenance p = locator.locate(doc, "54-year-old").orElseThrow();
        assertThat(doc.substring(p.start(), p.end())).isEqualTo("54-year-old");
        assertThat(p.quote()).isEqualTo("54-year-old");
    }

    @Test
    void ignoresCaseAndWhitespaceRunsAndReturnsTheDocumentsOwnText() {
        String doc = "Report\nPatient:   Mr J.T.O.\n\n   Age: 67 years";
        Provenance p = locator.locate(doc, "patient: mr j.t.o. age: 67").orElseThrow();
        assertThat(p.quote()).isEqualTo("Patient:   Mr J.T.O.\n\n   Age: 67");
        assertThat(doc.substring(p.start(), p.end())).isEqualTo(p.quote());
    }

    @Test
    void treatsTypographicDashesAsHyphens() {
        String doc = "piperacillin–tazobactam was started";
        assertThat(locator.locate(doc, "piperacillin-tazobactam")).isPresent();
    }

    @Test
    void countsOffsetsInCodePointsNotUtf16Units() {
        String doc = "😀 smile then rash on day 2";
        Provenance p = locator.locate(doc, "rash on day 2").orElseThrow();
        int utf16Start = doc.indexOf("rash");
        assertThat(p.start()).isEqualTo(utf16Start - 1);
        assertThat(p.end() - p.start()).isEqualTo("rash on day 2".length());
    }

    @Test
    void rejectsQuotesThatAreAbsentOrTooShort() {
        String doc = "No rash was seen.";
        assertThat(locator.locate(doc, "urticaria")).isEmpty();
        assertThat(locator.locate(doc, "No")).isEmpty();
        assertThat(locator.locate(doc, null)).isEqualTo(Optional.empty());
    }

    @Test
    void splitsAnEllipsisQuoteIntoPiecesAndReportsMissingQuotes() {
        String doc = "She took amoxicillin 500 mg. Three days later she developed a rash.";
        QuoteLocator.Located located = locator.locateAll(doc, List.of("amoxicillin 500 mg ... developed a rash", "invented text"));
        assertThat(located.found()).extracting(Provenance::quote).containsExactly("amoxicillin 500 mg", "developed a rash");
        assertThat(located.missing()).containsExactly("invented text");
    }
}
