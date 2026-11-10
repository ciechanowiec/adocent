package eu.ciechanowiec.adocent.rule.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.CodePointText;
import eu.ciechanowiec.adocent.rule.LanguageText;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.converter.ConvertWith;
import org.junit.jupiter.params.provider.ValueSource;

class LegalLatinBoundaryTest {

    private static final int WRAPPED_END_COLUMN = 31;

    private static final int WRAPPED_START_COLUMN = 13;

    private static final LegalLatin CHECK = new LegalLatin(new Vocabulary(Set.of()));

    @ParameterizedTest
    @ValueSource(
        strings = {"\"a contrario\"", "\"`a contrario`\"", "[U+201E]a contrario[U+201D]", "`a contrario`",
            "'a contrario'", "'`a contrario`'", "[U+201C]a contrario[U+201D]", "[U+2018]a contrario[U+2019]",
            "[U+201A]a contrario[U+2019]", "[U+201E]a contrario[U+201C]", "\"a\ncontrario\"",
            "+a contrario+", "// a contrario", ":opis: a contrario", "[source,text]\n----\na contrario\n----",
            "[.lang-la]\n[source,text]\n----\na contrario\n----", "[.lang-la]\n[quote]\n____\na contrario\n____",
            "[quote]\n____\na contrario\n____", "[quote]\na contrario",
            "Dowód.footnote:[<<raport>>, strona 1: \"+a contrario+\".]",
            "Uwaga.footnote:[_a contrario_, Warszawa 2026.]",
            "Uwaga.footnote:[\"a contrario\", Warszawa 2026.]",
            "Uwaga.footnote:[https://example.com[_a contrario_], Warszawa 2026.]"}
    )
    void preservesQuotationsTitlesAndNonprose(@ConvertWith(CodePointText.class) String body, @TempDir Path root) {
        assertEquals(List.of(), new LanguageText(root, Language.POLISH).checked(CHECK, body), body);
    }

    @Test
    void protectsAnExactSourceTitleWhileCheckingOtherItalics(@TempDir Path root) {
        String body = """
            Tytuł _A contrario_ pozostaje bez zmian. Sąd stosuje _a contrario_.

            [.lang-la]
            Tytuł _A contrario_ pozostaje bez zmian. Sąd stosuje _a contrario_.

            [bibliography]
            == Źródła

            . [[raport,Raport]]_A contrario_
            [horizontal.source-fields]
            Tytuł:: A contrario
            Typ:: Raport
            Nie zarchiwizowano:: a contrario
            """;
        List<Finding> found = new LanguageText(root, Language.POLISH).checked(CHECK, body);
        assertEquals(2, found.size());
        assertEquals(List.of(3, 6), found.stream().map(finding -> finding.span().startLine()).toList());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"pomoc de minimis", "_pomoc de minimis_", "[.lang-la]#pomoc de minimis#",
            "Uwaga.footnote:[Otrzymano pomoc de minimis.]"}
    )
    void protectsOnlyTheDeclaredWholeName(String body, @TempDir Path root) {
        LegalLatin named = new LegalLatin(new Vocabulary(Set.of("pomoc de minimis")));
        assertEquals(List.of(), new LanguageText(root, Language.POLISH).checked(named, body));
        assertEquals(1, new LanguageText(root, Language.POLISH).checked(named, body + "\n\nSkutek de minimis.").size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Pomoc de minimis", "pomocy de minimis", "pomoc de minimisowa", "pomoc de minimis2"})
    void preservesCaseAndWholeWordBoundariesOfNames(String body, @TempDir Path root) {
        LegalLatin named = new LegalLatin(new Vocabulary(Set.of("pomoc de minimis")));
        int expected = body.endsWith("minimis") ? 1 : 0;
        assertEquals(expected, new LanguageText(root, Language.POLISH).checked(named, body).size());
    }

    @Test
    void singleWordVocabularyEntriesCannotWaiveTheExpression(@TempDir Path root) {
        LegalLatin named = new LegalLatin(new Vocabulary(Set.of("de", "minimis", "squeeze-out", "sell-out")));
        assertEquals(
            3, new LanguageText(root, Language.POLISH).checked(named, "de minimis, squeeze-out, sell-out").size()
        );
    }

    @Test
    @SneakyThrows
    void keepsPhysicalCoordinatesAcrossAnIncludedWrappedPhrase(@TempDir Path root) {
        Files.writeString(root.resolve("part.adoc"), "Sąd stosuje lex\nspecialis derogat legi generali.\n");
        List<Finding> found = new LanguageText(root, Language.POLISH).checked(CHECK, "include::part.adoc[]");
        assertEquals(1, found.size());
        Finding finding = found.getFirst();
        assertEquals(Path.of("part.adoc"), finding.span().path());
        assertEquals(1, finding.span().startLine());
        assertEquals(WRAPPED_START_COLUMN, finding.span().startColumn());
        assertEquals(2, finding.span().endLine());
        assertEquals(WRAPPED_END_COLUMN, finding.span().endColumn());
    }

    @Test
    void checksOrdinaryWrappedNotesIndependently(@TempDir Path root) {
        List<Finding> found = new LanguageText(root, Language.POLISH).checked(
            CHECK, "Uwaga.footnote:[Skutek ex\ntunc.] Ex\n\npost."
        );
        assertEquals(1, found.size());
        assertEquals(3, found.getFirst().span().startLine());
        assertEquals(4, found.getFirst().span().endLine());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"'a contrario'", "\"a contrario\"", "[U+201C]a contrario[U+201D]", "'`a contrario`'",
            "[U+201E]a contrario[U+201D]", "[U+2018]a contrario[U+2019]"}
    )
    void preservesFindingsBesideQuotesWithoutJoiningAcrossThem(
        @ConvertWith(CodePointText.class) String quoted, @TempDir Path root
    ) {
        assertEquals(
            2, new LanguageText(root, Language.POLISH).checked(CHECK, "a contrario; " + quoted + "; a contrario").size()
        );
        assertEquals(List.of(), new LanguageText(root, Language.POLISH).checked(CHECK, "a " + quoted + " contrario"));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"O'Connor stosuje a contrario. D'Artagnan wyjaśnia skutek.",
            "O[U+2019]Connor stosuje a contrario. D[U+2019]Artagnan wyjaśnia skutek.",
            "Autorski rock'n'roll i skutek a contrario.", "Wariant a contrario's pozostaje obcy."}
    )
    void keepsApostrophesFromOpeningQuotations(@ConvertWith(CodePointText.class) String body, @TempDir Path root) {
        assertEquals(1, new LanguageText(root, Language.POLISH).checked(CHECK, body).size());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"[U+201E]cytat[U+201C] a contrario [U+201C]drugi[U+201D]",
            "[U+201E]cytat[U+201D] a contrario [U+201C]drugi[U+201D]",
            "[U+201C]cytat[U+201D] a contrario [U+201E]drugi[U+201C]",
            "[U+201E]cytat[U+201C]a contrario[U+201C]drugi[U+201D]"}
    )
    void keepsProseBetweenMixedQuotationStylesVisible(
        @ConvertWith(CodePointText.class) String body, @TempDir Path root
    ) {
        List<Finding> found = new LanguageText(root, Language.POLISH).checked(CHECK, body);
        assertEquals(1, found.size(), body);
        assertEquals(body.indexOf("a contrario") + 1, found.getFirst().span().startColumn());
        assertEquals(body.indexOf("a contrario") + "a contrario".length(), found.getFirst().span().endColumn());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"[U+201E]a contrario[U+201C] [U+201C]squeeze-out[U+201D]",
            "[U+201E]a contrario[U+201D] [U+201C]squeeze-out[U+201D]",
            "[U+201C]a contrario[U+201D] [U+201E]squeeze-out[U+201C]",
            "[U+201E]a contrario[U+201C][U+201C]squeeze-out[U+201D]"}
    )
    void protectsAdjacentQuotationsWithDifferentClosingMarks(
        @ConvertWith(CodePointText.class) String body, @TempDir Path root
    ) {
        assertEquals(List.of(), new LanguageText(root, Language.POLISH).checked(CHECK, body));
        assertEquals(List.of(), new LanguageText(root, Language.POLISH).checked(CHECK, "a " + body + " contrario"));
    }
}
