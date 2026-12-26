package eu.ciechanowiec.adocent.rule.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.CodePointText;
import eu.ciechanowiec.adocent.notation.LegalReplacement;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import eu.ciechanowiec.adocent.rule.LanguageText;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.converter.ConvertWith;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class LegalLatinTest {

    private static final int FOURTH_EXPRESSION_COLUMN = 67;

    private static final int THIRD_EXPRESSION_COLUMN = 53;

    private static final int SECOND_EXPRESSION_COLUMN = 38;

    private static final LegalLatin CHECK = new LegalLatin(new Vocabulary(Set.of()));

    @ParameterizedTest
    @MethodSource("replacements")
    void reportsEveryExpressionWithoutChangingItsMeaning(LegalReplacement entry, @TempDir Path root) {
        String phrase = entry.source().toUpperCase(Locale.ROOT);
        List<Finding> found = new LanguageText(root, Language.POLISH).checked(
            CHECK, "Sens " + phrase + " pozostaje jasny."
        );
        assertEquals(1, found.size(), entry.source());
        assertEquals(Optional.of(entry.replacement()), found.getFirst().replacement());
        assertTrue(found.getFirst().message().contains(phrase));
        assertEquals(6, found.getFirst().span().startColumn());
        assertEquals(5 + phrase.length(), found.getFirst().span().endColumn());
    }

    @ParameterizedTest
    @MethodSource("replacements")
    void acceptsEveryPolishReplacementAndProtectsItsQuotedOriginal(LegalReplacement entry, @TempDir Path root) {
        String body = "Sens " + entry.replacement() + " pozostaje jasny. Cytat: \"" + entry.source() + "\".";
        assertEquals(List.of(), new LanguageText(root, Language.POLISH).checked(CHECK, body));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Sąd stosuje a contrario.", "Sąd stosuje _a contrario_.", "Sąd stosuje *a contrario*.",
            "Sąd stosuje #a contrario#.", "Sąd stosuje [.lang-la]#a contrario#.",
            "Sąd stosuje [.lang-la]_a contrario_.", "[.lang-la]\na contrario", "[.lang-la]\n--\na contrario\n--",
            "[.lang-la]\n====\na contrario\n====", "== A contrario", "* a contrario", ".a contrario\n|===\n|Opis\n|===",
            "|===\n|a contrario\n|===", "Uwaga.footnote:[Sąd stosuje a contrario.]",
            "Uwaga.footnote:[Sąd stosuje [.lang-la]#a contrario#.]", "Sąd stosuje a\ncontrario.",
            "Sąd stosuje a\tcontrario.", "Sąd stosuje a[U+00A0]contrario.", "Sąd stosuje a[U+202F]contrario.",
            "Sąd stosuje a[U+2009]contrario.", "Sąd stosuje _a_ contrario.", "Sąd stosuje [.lang-la]#a# contrario."}
    )
    void checksEveryAuthoredOwnerAndVisibleEmphasis(@ConvertWith(CodePointText.class) String body, @TempDir Path root) {
        assertEquals(1, new LanguageText(root, Language.POLISH).checked(CHECK, body).size(), body);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"a\n\ncontrario", "* a\n* contrario", "|===\n|a |contrario\n|===", "a `opis` contrario",
            "a \"opis\" contrario", "a footnote:[opis] contrario", "xa contrario", "a contrarios",
            "a contrario2", "a contrario_name", "a contrario[U+0301]", "a\n\n== Contrario", "a. Contrario"}
    )
    void leavesOtherWordsAndSeparateOwnersOutsideTheClosedList(
        @ConvertWith(CodePointText.class) String body, @TempDir Path root
    ) {
        assertEquals(List.of(), new LanguageText(root, Language.POLISH).checked(CHECK, body), body);
    }

    @Test
    void choosesOneLongestPhraseAtEachPosition(@TempDir Path root) {
        List<Finding> found = new LanguageText(root, Language.POLISH).checked(
            CHECK, "Lex specialis derogat legi generali; lex specialis; in bona fide; bona fide."
        );
        assertEquals(
            List.of(
                "przepis szczególny ma pierwszeństwo przed ogólnym", "przepis szczególny", "w dobrej wierze",
                "w dobrej wierze"
            ), found.stream().map(finding -> finding.replacement().orElseThrow()).toList()
        );
        assertEquals(
            List.of(1, SECOND_EXPRESSION_COLUMN, THIRD_EXPRESSION_COLUMN, FOURTH_EXPRESSION_COLUMN), found.stream().map(
                finding -> finding.span().startColumn()
            ).toList()
        );
    }

    @Test
    void qualifiesRetrospectiveEffectsAndTheExactInstitutionName(@TempDir Path root) {
        List<Finding> found = new LanguageText(root, Language.POLISH).checked(
            CHECK, "Skutek ex tunc, ab initio i de minimis."
        );
        assertEquals(3, found.size());
        assertTrue(found.getFirst().message().contains("zdarzenie"));
        assertTrue(found.get(1).message().contains("zdarzenie"));
        assertTrue(found.getLast().message().contains("'pomoc de minimis'"));
    }

    private static List<LegalReplacement> replacements() {
        return PolishLegalNotation.replacements();
    }
}
