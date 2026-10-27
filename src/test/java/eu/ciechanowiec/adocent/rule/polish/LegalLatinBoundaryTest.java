package eu.ciechanowiec.adocent.rule.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.rule.PolishText;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class LegalLatinBoundaryTest {

    private static final LegalLatin CHECK = new LegalLatin(new Vocabulary(Set.of()));

    @ParameterizedTest
    @ValueSource(
        strings = {"\"a contrario\"", "\"`a contrario`\"", "\u201ea contrario\u201d", "`a contrario`",
            "'a contrario'", "'`a contrario`'", "\u201ca contrario\u201d", "\u2018a contrario\u2019",
            "\u201aa contrario\u2019", "\u201ea contrario\u201c", "\"a\ncontrario\"",
            "+a contrario+", "// a contrario", ":opis: a contrario", "[source,text]\n----\na contrario\n----",
            "[.lang-la]\n[source,text]\n----\na contrario\n----", "[.lang-la]\n[quote]\n____\na contrario\n____",
            "[quote]\n____\na contrario\n____", "[quote]\na contrario",
            "Dowód.footnote:[<<raport>>, strona 1: \"+a contrario+\".]",
            "Uwaga.footnote:[_a contrario_, Warszawa 2026.]",
            "Uwaga.footnote:[\"a contrario\", Warszawa 2026.]",
            "Uwaga.footnote:[https://example.com[_a contrario_], Warszawa 2026.]"}
    )
    void preservesQuotationsTitlesAndNonprose(String body, @TempDir Path root) {
        assertEquals(List.of(), new PolishText(root).checked(CHECK, body), body);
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
        List<Finding> found = new PolishText(root).checked(CHECK, body);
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
        assertEquals(List.of(), new PolishText(root).checked(named, body));
        assertEquals(1, new PolishText(root).checked(named, body + "\n\nSkutek de minimis.").size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Pomoc de minimis", "pomocy de minimis", "pomoc de minimisowa", "pomoc de minimis2"})
    void preservesCaseAndWholeWordBoundariesOfNames(String body, @TempDir Path root) {
        LegalLatin named = new LegalLatin(new Vocabulary(Set.of("pomoc de minimis")));
        int expected = body.endsWith("minimis") ? 1 : 0;
        assertEquals(expected, new PolishText(root).checked(named, body).size());
    }

    @Test
    void singleWordVocabularyEntriesCannotWaiveTheExpression(@TempDir Path root) {
        LegalLatin named = new LegalLatin(new Vocabulary(Set.of("de", "minimis", "squeeze-out", "sell-out")));
        assertEquals(3, new PolishText(root).checked(named, "de minimis, squeeze-out, sell-out").size());
    }

    @Test
    @SneakyThrows
    void keepsPhysicalCoordinatesAcrossAnIncludedWrappedPhrase(@TempDir Path root) {
        Files.writeString(root.resolve("part.adoc"), "Sąd stosuje lex\nspecialis derogat legi generali.\n");
        List<Finding> found = new PolishText(root).checked(CHECK, "include::part.adoc[]");
        assertEquals(1, found.size());
        Finding finding = found.getFirst();
        assertEquals(Path.of("part.adoc"), finding.span().path());
        assertEquals(1, finding.span().startLine());
        assertEquals(13, finding.span().startColumn());
        assertEquals(2, finding.span().endLine());
        assertEquals(31, finding.span().endColumn());
    }

    @Test
    void checksOrdinaryWrappedNotesIndependently(@TempDir Path root) {
        List<Finding> found = new PolishText(root).checked(CHECK, "Uwaga.footnote:[Skutek ex\ntunc.] Ex\n\npost.");
        assertEquals(1, found.size());
        assertEquals(3, found.getFirst().span().startLine());
        assertEquals(4, found.getFirst().span().endLine());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"'a contrario'", "\"a contrario\"", "\u201ca contrario\u201d", "'`a contrario`'",
            "\u201ea contrario\u201d", "\u2018a contrario\u2019"}
    )
    void preservesFindingsBesideQuotesWithoutJoiningAcrossThem(String quoted, @TempDir Path root) {
        assertEquals(2, new PolishText(root).checked(CHECK, "a contrario; " + quoted + "; a contrario").size());
        assertEquals(List.of(), new PolishText(root).checked(CHECK, "a " + quoted + " contrario"));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"O'Connor stosuje a contrario. D'Artagnan wyjaśnia skutek.",
            "O\u2019Connor stosuje a contrario. D\u2019Artagnan wyjaśnia skutek.",
            "Autorski rock'n'roll i skutek a contrario.", "Wariant a contrario's pozostaje obcy."}
    )
    void keepsApostrophesFromOpeningQuotations(String body, @TempDir Path root) {
        assertEquals(1, new PolishText(root).checked(CHECK, body).size());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"\u201ecytat\u201c a contrario \u201cdrugi\u201d",
            "\u201ecytat\u201d a contrario \u201cdrugi\u201d",
            "\u201ccytat\u201d a contrario \u201edrugi\u201c",
            "\u201ecytat\u201ca contrario\u201cdrugi\u201d"}
    )
    void keepsProseBetweenMixedQuotationStylesVisible(String body, @TempDir Path root) {
        List<Finding> found = new PolishText(root).checked(CHECK, body);
        assertEquals(1, found.size(), body);
        assertEquals(body.indexOf("a contrario") + 1, found.getFirst().span().startColumn());
        assertEquals(body.indexOf("a contrario") + "a contrario".length(), found.getFirst().span().endColumn());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"\u201ea contrario\u201c \u201csqueeze-out\u201d",
            "\u201ea contrario\u201d \u201csqueeze-out\u201d",
            "\u201ca contrario\u201d \u201esqueeze-out\u201c",
            "\u201ea contrario\u201c\u201csqueeze-out\u201d"}
    )
    void protectsAdjacentQuotationsWithDifferentClosingMarks(String body, @TempDir Path root) {
        assertEquals(List.of(), new PolishText(root).checked(CHECK, body));
        assertEquals(List.of(), new PolishText(root).checked(CHECK, "a " + body + " contrario"));
    }
}
