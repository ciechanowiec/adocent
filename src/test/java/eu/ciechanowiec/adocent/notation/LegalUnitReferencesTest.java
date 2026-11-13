package eu.ciechanowiec.adocent.notation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.host.CodePointText;
import java.util.List;
import java.util.regex.MatchResult;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.converter.ConvertWith;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Legal identifiers retain exact spans and cannot start inside another word or identifier.
 */
class LegalUnitReferencesTest {

    @ParameterizedTest
    @ValueSource(
        strings = {
            "art. 21^2^a", "art. 21²a", "art. 21^1^-21^16^", "ust. 2 i 2a",
            "pkt 2, 4 oraz 7", "art. 21, 22, and 23", "art. 21 or 23", "art. 21\n-\n23",
            "art.\n21", "art.[U+00A0]21", "art.[U+202F]21", "art. 21[U+2013]23",
            "Art. 21", "ART. 21", "§ 1¹²³⁴⁵⁶⁷⁸⁹⁰a", "ust. 2 albo 3", "ust. 2 lub 3", "art. 14na", "art. 119zzk",
            "art. 14k-14nb", "§ 2a", "art. 14NA", "Artykuł 9", "artykułu 14na", "artykułach 5 i 6", "Paragraf 7"
        }
    )
    void retainsTheWholeReferenceAtItsOriginalPosition(@ConvertWith(CodePointText.class) String reference) {
        String text = "Before " + reference + " after 210.";
        List<MatchResult> matches = new LegalUnitReferences(text).matches();
        assertEquals(List.of(reference), matches.stream().map(MatchResult::group).toList());
        assertEquals(text.indexOf(reference), matches.getFirst().start());
        assertEquals(text.indexOf(reference) + reference.length(), matches.getFirst().end());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "cart. 210", "counterart. 210", "word§ 210", "item_pkt 210", "item2nr 210",
            "part. 210", "lit. a", "art. twenty-one", "tiret pierwsze", "art. 21^2",
            "art. 21^2^Abcd", "art. 21^2^abcd", "art. 21[U+0301]", "art. 21_2"
        }
    )
    void doesNotTreatOtherWordsOrPartialDesignationsAsNumericUnitReferences(
        @ConvertWith(CodePointText.class) String text
    ) {
        assertEquals(List.of(), new LegalUnitReferences(text).matches());
    }
}
