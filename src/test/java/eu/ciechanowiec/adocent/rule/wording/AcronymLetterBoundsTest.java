package eu.ciechanowiec.adocent.rule.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.Locale;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Full titles with many linking words preserve acronym semantics without enumerating their subsets.
 */
@ParameterizedClass
@EnumSource(Language.class)
class AcronymLetterBoundsTest {

    private static final int LONG_INTERIOR = 40;

    private final Language language;

    AcronymLetterBoundsTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(ints = {30, 31, 32, 40, 64, 200})
    void matchesBeyondTheIntegerBitShiftBoundary(int count) {
        assertTrue(AcronymExpansions.matches(this.name(count), "BA"));
    }

    @ParameterizedTest
    @ValueSource(ints = {30, 64, 200})
    void rejectsALongNearMatchWithoutExploringEveryLinkSelection(int count) {
        String supplied = this.link().toUpperCase(Locale.ROOT).substring(0, 1);
        String letters = "B" + supplied.repeat(count / 2) + "X";
        assertFalse(AcronymExpansions.matches(this.name(count), letters));
    }

    @Test
    void preservesTheForwardExpansionAndItsOriginalStart() {
        String acronym = this.language == Language.ENGLISH ? "BOA" : "BIA";
        String text = this.name(LONG_INTERIOR) + " (" + acronym + ")";
        assertEquals(Set.of(acronym), AcronymExpansions.in(text));
        assertEquals(0, AcronymExpansions.located(text).getFirst().first());
    }

    @Test
    void keepsHyphenatedPartsSeparateWhileSkippingInteriorLinks() {
        String name = this.name(LONG_INTERIOR);
        String text = this.language == Language.ENGLISH ? name + " work group (BA-WG)"
            : name + " grupa robocza (BA-GR)";
        String acronym = this.language == Language.ENGLISH ? "BA-WG" : "BA-GR";
        assertEquals(Set.of(acronym), AcronymExpansions.in(text));
        assertEquals(Set.of(), AcronymExpansions.in(text.replace(acronym, "BW-AG")));
    }

    @Test
    void permitsAPrefixInOnePartWhenTheWholeExpansionHasSeveralWords() {
        assertEquals(Set.of("BA-A"), AcronymExpansions.in("bank " + this.archive() + " (BA-A)"));
        assertFalse(AcronymExpansions.matches("bank", "BA"));
    }

    @Test
    void preservesMandatoryEndpointsAndExactlyOneIgnoredTrailingWord() {
        assertFalse(AcronymExpansions.matches(this.link() + " bank " + this.archive(), "BA"));
        assertTrue(AcronymExpansions.matches("bank " + this.archive() + " " + this.link(), "BA"));
        assertFalse(AcronymExpansions.matches("bank " + this.archive() + " " + this.link() + " " + this.link(), "BA"));
        assertFalse(
            AcronymExpansions.matches(
                "bank " + this.link().toUpperCase(Locale.ROOT)
                    + " " + this.archive(), "BA"
            )
        );
    }

    @Test
    void preservesLeadingRunsInteriorConsonantsAndTheSingleWordException() {
        String identifier = this.language == Language.ENGLISH ? "identifier" : "identyfikator";
        String unique = this.language == Language.ENGLISH ? "unique" : "unikalny";
        String therapy = this.language == Language.ENGLISH ? "electrotherapy" : "elektroterapia";
        assertTrue(AcronymExpansions.matches(unique + " " + identifier, "UID"));
        assertTrue(AcronymExpansions.matches(therapy, "ET"));
        assertFalse(AcronymExpansions.matches(identifier, "ID"));
        assertFalse(AcronymExpansions.matches(unique, "UU"));
    }

    private String name(int links) {
        return "bank " + (this.link() + " ").repeat(links) + this.archive();
    }

    private String link() {
        return this.language == Language.ENGLISH ? "of" : "i";
    }

    private String archive() {
        return this.language == Language.ENGLISH ? "archive" : "archiwum";
    }
}
