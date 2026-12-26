package eu.ciechanowiec.adocent.document.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.inline.AnchorText;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ReferenceOptionNamingTest {

    private static final AnchorText LINTING = new AnchorText(Map.of("linting", "an audit"));

    @Test
    void removesNativeQuoteEscapesWithoutMovingTheQuotedWord() {
        String written = "Use xref:#term[\"The \\\"quoted\\\" term\",role=jump].";
        ReferenceNaming naming = new ReferenceNaming(written);
        assertEquals("Use The \"quoted\" term.", naming.shown());
        int start = naming.shown().indexOf("quoted");
        assertEquals(written.indexOf("quoted"), naming.at(start));
        assertEquals(written.indexOf("quoted") + "quoted".length(), naming.past(start + "quoted".length()));
        assertFalse(naming.blanked().contains("role=jump"));
    }

    @Test
    void usesTheSharedClosingBracketBoundaryAndRetainsTheFollowingWordPosition() {
        String written = "Use xref:#term[\"The closing \\] mark\",role=jump].";
        ReferenceNaming naming = new ReferenceNaming(written);
        assertEquals("Use The closing ] mark.", naming.shown());
        assertEquals(written.indexOf("mark"), naming.at(naming.shown().indexOf("mark")));
        assertEquals(written.indexOf("\\]") + 2, naming.past(naming.shown().indexOf(']') + 1));
        assertFalse(naming.blanked().contains("role=jump"));
    }

    @Test
    void keepsAClosingBracketInsideAnAutomaticLabelOption() {
        ReferenceNaming naming = new ReferenceNaming("Read xref:#linting[role=\"a\\]b\"] now.", LINTING);
        assertEquals("Read an audit now.", naming.shown());
        assertFalse(naming.blanked().contains("b"));
    }

    @Test
    void excludesNativeOptionsAndQuoteDelimitersWithoutMovingSuppliedWords() {
        String written = "Use xref:#part[\"Payment Dates, Fees\",role=jump] now.";
        ReferenceNaming naming = new ReferenceNaming(written);
        assertEquals("Use Payment Dates, Fees now.", naming.shown());
        assertFalse(naming.blanked().contains("role=jump"));
        int shown = naming.shown().indexOf("Fees");
        int original = written.indexOf("Fees");
        assertEquals(original, naming.at(shown));
        assertEquals(original + "Fees".length(), naming.past(shown + "Fees".length()));
    }

    @Test
    void suppliesTheTargetTitleWhenOnlyNativeOptionsWereWritten() {
        ReferenceNaming naming = new ReferenceNaming("Read xref:#linting[role=jump] now.", LINTING);
        assertEquals("Read an audit now.", naming.shown());
        assertTrue(naming.inserted("Read ".length(), "Read an audit".length()));
        assertFalse(naming.blanked().contains("role=jump"));
    }
}
