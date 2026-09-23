package eu.ciechanowiec.adocent.rule.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
}
