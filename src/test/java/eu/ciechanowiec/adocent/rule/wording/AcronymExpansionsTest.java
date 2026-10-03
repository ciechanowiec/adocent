package eu.ciechanowiec.adocent.rule.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Expansion wording retains its ordinary capitalization while its initials identify the acronym.
 */
class AcronymExpansionsTest {

    @ParameterizedTest
    @ValueSource(
        strings = {
            "_web application firewall (WAF)_",
            "__web application firewall (WAF)__",
            "_web application firewall_ (WAF)",
            "web _application_ firewall (WAF)",
            "_web application\nfirewall (WAF)_",
            "_Web Application Firewall (WAF)_",
            "_civil society organizations (CSOs)_",
            "_żółty znak wodny (ŻZW)_",
            "_near real-time (NRT)_",
            "_near real-time_ (NRT)",
            "near _real-time_ (NRT)",
            "_żółto-zielony znacznik_ (ŻZZ)"
        }
    )
    void recognizesItalicExpansionsAtTheirOriginalOffsets(String wording) {
        String term = wording.substring(wording.indexOf('(') + 1, wording.indexOf(')'));
        int first = Math.toIntExact(wording.chars().takeWhile(character -> character == '_').count());
        assertEquals(
            List.of(new AcronymExpansion(term, first, wording.indexOf(term))), AcronymExpansions.located(wording)
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "\\_web application firewall (WAF)_",
            "_web application firewall (WAF)",
            "_web application firewall (WAF)__",
            "__web application firewall (WAF)_",
            "prefix_web application firewall (WAF)_",
            "_web application firewall (WAF)_suffix",
            "_web application firewall (WAF)\\_",
            "_web application gateway (WAF)_"
        }
    )
    void doesNotTurnLiteralUnderscoresOrWrongInitialsIntoAnExpansion(String wording) {
        assertEquals(Set.of(), AcronymExpansions.in(wording));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "gross national income (GNI)",
            "Gross national income (GNI)",
            "The report compares gross national income (GNI).",
            "The report compares gross   national income (GNI)."
        }
    )
    void recognizesMatchingInitialsInOrdinaryCase(String wording) {
        assertEquals(Set.of("GNI"), AcronymExpansions.in(wording));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Gross National Income (GNI)",
            "A Named Measure (GNI)"
        }
    )
    void retainsPreviouslyAcceptedCapitalizedForms(String wording) {
        assertEquals(Set.of("GNI"), AcronymExpansions.in(wording));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "gross national income (GDP)",
            "The value is (GNI).",
            "(GNI)",
            "national income (GNI)",
            "gross national income: (GNI)",
            "gross national (GN)",
            "one two three four five six (OTTFFS)"
        }
    )
    void rejectsParenthesesWithoutAnAcceptedExpansion(String wording) {
        assertEquals(Set.of(), AcronymExpansions.in(wording));
    }

    @Test
    void recognizesTheDemonstratedPluralAndUnicodeInitials() {
        assertEquals(
            Set.of("CSOs", "ŻZW"), AcronymExpansions.in(
                "civil society organizations (CSOs), żółty znak wodny (ŻZW)"
            )
        );
    }

    @Test
    void recognizesSeveralExpansionsInOneLine() {
        assertEquals(
            Set.of("GNI", "GDP"),
            AcronymExpansions.in("gross national income (GNI) and gross domestic product (GDP)")
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Each record has a universally unique identifier (UUID).",
            "Każdy rekord ma uniwersalny unikalny identyfikator (UUID).",
            "The record keeps its universally unique\nidentifier (UUID).",
            "The record keeps its _universally unique identifier_ (UUID)."
        }
    )
    void recognizesAWordSupplyingALongerLeadingRunOfLetters(String wording) {
        assertEquals(Set.of("UUID"), AcronymExpansions.in(wording));
    }

    @Test
    void startsTheExpansionAtTheFirstWordThatSpellsTheAcronym() {
        String wording = "Each record has a universally unique identifier (UUID).";
        assertEquals(
            List.of(new AcronymExpansion("UUID", wording.indexOf("universally"), wording.indexOf("UUID"))),
            AcronymExpansions.located(wording)
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Each record has a universally unique number (UUID).",
            "Each record has a unique identifier (UUID).",
            "Each record has a universally unique dentifier (UUID).",
            "Each record has an identifier (IDEN).",
            "Each record has a universally identifier (UUID)."
        }
    )
    void rejectsWordsThatDoNotSpellTheAcronymFromTheirLeadingLetters(String wording) {
        assertEquals(Set.of(), AcronymExpansions.in(wording));
    }
}
