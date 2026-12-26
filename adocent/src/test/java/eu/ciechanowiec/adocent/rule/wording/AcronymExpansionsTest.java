package eu.ciechanowiec.adocent.rule.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
        assertEquals(List.of(placed(term, first, wording.indexOf(term), true)), placed(wording));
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
            List.of(
                new AcronymExpansion(
                    "UUID", wording.indexOf("universally"), wording.indexOf("UUID"), "universally unique identifier",
                    "UUID", true
                )
            ), AcronymExpansions.located(wording)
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

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "electroconvulsive therapy (ECT)|ECT",
            "Interpersonal therapy (IPT)|IPT",
            "the data warehouse (DWH)|DWH",
            "Rooms use chlorofluorocarbons (CFCs).|CFCs",
            "terapia interpersonalna (TIP)|TIP",
            "Strażnik ma radiotelefon przenośny (RTP).|RTP",
            "Lekarz wykonał elektrokardiogram (EKG).|EKG"
        }
    )
    void recognizesConsonantsFromInsideAWordAfterItsInitial(String wording, String term) {
        assertEquals(Set.of(term), AcronymExpansions.in(wording));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Each record has a unique identifier (UUID).",
            "Each record has an identifier (IDEN).",
            "The team ran convulsive therapy (ECT).",
            "Rooms use fluorocarbons (CFCs).",
            "Każdy rekord ma unikalny identyfikator (UUID).",
            "Każdy rekord ma identyfikator (IDEN).",
            "Lekarz wykonał kardiogram (EKG)."
        }
    )
    void rejectsInnerVowelsLeadingRunsOfOneWordAndMissingInitials(String wording) {
        assertEquals(Set.of(), AcronymExpansions.in(wording));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Rest helps with chronic fatigue syndrome, or CFS, in most cases.|CFS",
            "Compare gross national income, or GNI.|GNI",
            "Porównaj produkt krajowy brutto, czyli PKB.|PKB",
            "To ciężka postać zespołu napięcia przedmiesiączkowego, czyli ZNP, która wraca.|ZNP"
        }
    )
    void recognizesAFullNameBeforeCommaOr(String wording, String term) {
        assertEquals(Set.of(term), AcronymExpansions.in(wording));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Compare gross national income or GNI.",
            "Compare the yearly totals, or GNI.",
            "Compare gross national income, or GNIX.",
            "Porównaj produkt krajowy brutto czyli PKB.",
            "Porównaj roczne sumy, czyli PKB."
        }
    )
    void rejectsCommaOrWithoutTheCommaOrMatchingWords(String wording) {
        assertEquals(Set.of(), AcronymExpansions.in(wording));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "PIRA (Programme for International Reading Assessment) measures skills.|PIRA",
            "PIRA (Programme for International Reading Assessment, Program Oceny) mierzy umiejętności.|PIRA",
            "GNI (gross national income) rose.|GNI",
            "ZUS (Zakład Ubezpieczeń Społecznych) wypłaca świadczenia.|ZUS",
            "PKB (produkt krajowy brutto) wzrósł.|PKB"
        }
    )
    void recognizesAFullNameAfterTheAcronym(String wording, String term) {
        assertEquals(List.of(placed(term, 0, 0, false)), placed(wording));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "GNI (see below) rose.",
            "GNI (gross income) rose.",
            "PIRA (Programme for Reading Assessment) measures skills.",
            "GNI (gross national income rose.",
            "PKB (zobacz niżej) wzrósł.",
            "PKB (przychód brutto) wzrósł."
        }
    )
    void rejectsAParenthesisAfterTheAcronymThatDoesNotSpellIt(String wording) {
        assertEquals(Set.of(), AcronymExpansions.in(wording));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "the Open GI Fund Basic Rate (OGIF-BR) benefit|OGIF-BR",
            "the gross national income per capita (GNI-PC) value|GNI-PC",
            "fundusz pracy osób niepełnosprawnych (FP-ON) wspiera|FP-ON"
        }
    )
    void recognizesAHyphenatedAcronymSpelledPartByPart(String wording, String term) {
        assertEquals(Set.of(term), AcronymExpansions.in(wording));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "the Open GI Fund Rate (OGIF-BR) benefit",
            "the gross national income (GI-N) value",
            "ultraviolet radiation B (UV-B) passes",
            "fundusz pracy osób (FP-ON) wspiera"
        }
    )
    void rejectsAHyphenatedAcronymWhosePartsTheWordsDoNotSpell(String wording) {
        assertEquals(Set.of(), AcronymExpansions.in(wording));
    }

    private static List<String> placed(String wording) {
        return AcronymExpansions.located(wording).stream()
            .map(expansion -> placed(expansion.term(), expansion.first(), expansion.offset(), expansion.direct()))
            .toList();
    }

    private static String placed(String term, int first, int offset, boolean direct) {
        return "%s at %d, %d, %s".formatted(term, first, offset, direct ? "established" : "variant");
    }
}
