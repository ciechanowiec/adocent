package eu.ciechanowiec.adocent.document.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/**
 * Which wording a language role marks, and how the rest of the document stops reading it.
 */
class LanguageMarksTest {

    private static final Path FILE = Path.of("document.adoc");

    private static final String POLISH = "pl";

    private static final String ENGLISH = "en";

    private static final String POLISH_ROLE = "[.lang-pl]";

    @Test
    void keepsOnlyTheContentOfSpansMarkedWithTheLanguage() {
        DocumentSource source = source("The header reads [.lang-pl]#Terminy płatności# and [.lang-de]_Zahlung_.");
        String kept = new LanguageMarks(source).in(POLISH, UnaryOperator.identity()).getFirst().text();
        assertEquals("Terminy płatności", kept.strip());
        assertEquals(source.at(1).text().indexOf("Terminy"), kept.indexOf("Terminy"));
    }

    @Test
    void readsEveryDelimiterAMarkMayUse() {
        DocumentSource source = source(
            "A [.lang-pl]_sekcja_, a [.lang-pl]*sekcja*, a [.lang-pl]__sekcja__ and a pre[.lang-pl]##fiks##."
        );
        String kept = new LanguageMarks(source).in(POLISH, UnaryOperator.identity()).getFirst().text();
        assertEquals(List.of("sekcja", "sekcja", "sekcja", "fiks"), List.of(kept.strip().split("\\s+")));
    }

    @Test
    void readsAMarkedQuoteWithoutItsDelimiters() {
        DocumentSource source = source(
            "The sign reads \"[.lang-pl]#+Pokój #5; \"wolny\"+#\" and \"[.lang-en]#+Free+#\"."
        );
        LanguageMarks marks = new LanguageMarks(source);
        String kept = marks.in(POLISH, UnaryOperator.identity()).getFirst().text();
        assertEquals("Pokój #5;  wolny", kept.strip());
        assertEquals(source.at(1).text().indexOf("Pokój"), kept.indexOf("Pokój"));
        assertEquals("Free", marks.in(ENGLISH, UnaryOperator.identity()).getFirst().text().strip());
        assertTrue(marks.withoutQuotes().in(POLISH, UnaryOperator.identity()).getFirst().text().isBlank());
        assertEquals("The sign reads", new AuthorWording(source).masked().at(1).text().split("\"", -1)[0].strip());
    }

    @Test
    void masksTheNotationInsideAMarkedSpan() {
        DocumentSource source = source("See [.lang-pl]#plik `config.yml` w katalogu#.");
        String kept = new LanguageMarks(source).in(POLISH, new AuthorWording(source)::inline).getFirst().text();
        assertFalse(kept.contains("config"));
        assertTrue(kept.contains("plik") && kept.contains("katalogu"));
    }

    @Test
    void marksEveryLineOfABlockWithALanguageRole() {
        DocumentSource source = source(
            "Intro.", "", POLISH_ROLE, "____", "Najemca płaci czynsz.", "Termin mija jutro.", "____", "", "Outro."
        );
        Map<Integer, String> blocks = new LanguageMarks(source).blocks();
        assertEquals(Map.of(5, POLISH, 6, POLISH), blocks);
    }

    @Test
    void marksAParagraphWithALanguageRoleUpToItsEnd() {
        DocumentSource source = source(POLISH_ROLE, "Najemca płaci czynsz.", "Termin mija jutro.", "", "Outro.");
        assertEquals(Map.of(2, POLISH, 3, POLISH), new LanguageMarks(source).blocks());
    }

    @Test
    void endsAMarkedParagraphAtTheDelimiterOfItsEnclosingBlock() {
        DocumentSource source = source(
            ". Pierwszy akapit.", "+", "[.bad-example]", "====", "[.lang-en]", "The chairman opens the meeting.",
            "====", ". Drugi akapit opisuje imiona."
        );
        assertEquals(Map.of(6, ENGLISH), new LanguageMarks(source).blocks());
    }

    @Test
    void endsAMarkedParagraphAtAListContinuation() {
        DocumentSource source = source(
            ". Pierwszy akapit.", "+", "[.lang-en]", "The chair opens the meeting.", "+", "Drugi akapit."
        );
        assertEquals(Map.of(4, ENGLISH), new LanguageMarks(source).blocks());
    }

    @Test
    void endsAMarkedParagraphAtTheDelimiterOfAnEnclosingSidebar() {
        DocumentSource source = source(
            "****", POLISH_ROLE, "Najemca płaci czynsz.", "Termin mija jutro.", "****", "The tenant pays."
        );
        assertEquals(Map.of(3, POLISH, 4, POLISH), new LanguageMarks(source).blocks());
    }

    @Test
    void keepsDelimitedBlockOwnershipAcrossCommentsAndAttributes() {
        DocumentSource source = source(
            POLISH_ROLE, "// A comment.", ".Opis", "[role=example]", "====",
            "Pierwszy akapit.", "", "Drugi akapit.", "====", "Outside."
        );
        Map<Integer, String> blocks = new LanguageMarks(source).blocks();
        assertEquals(POLISH, blocks.get(6));
        assertEquals(POLISH, blocks.get(8));
        assertFalse(blocks.containsKey(10));
    }

    @Test
    void leavesCommentsAndAttributesOutOfMarkedWording() {
        DocumentSource source = source(
            POLISH_ROLE, "  // adocent-disable-next-line English.AmericanSpelling",
            "Najemca płaci czynsz.", "", ":attribute: wpis"
        );
        List<SourceLine> kept = new LanguageMarks(source).in(POLISH, UnaryOperator.identity());
        assertTrue(kept.get(1).text().isBlank());
        assertEquals("Najemca płaci czynsz.", kept.get(2).text());
    }

    @Test
    void doesNotExtendALanguageRolePastAVerbatimBlock() {
        DocumentSource source = source(
            POLISH_ROLE, "[source,text]", "----", "not prose", "----", "Unmarked prose."
        );
        assertFalse(new LanguageMarks(source).blocks().containsKey(6));
    }

    @Test
    void hidesMarkedWordingFromTheWordingOfTheDocument() {
        DocumentSource source = source(
            "The header reads [.lang-pl]#Terminy płatności#.", POLISH_ROLE, "Najemca płaci."
        );
        DocumentSource masked = new AuthorWording(source).masked();
        assertFalse(masked.at(1).text().contains("płatności"));
        assertTrue(masked.at(1).text().contains("The header reads"));
        assertTrue(masked.at(3).text().isBlank());
    }

    private static DocumentSource source(String... lines) {
        return new DocumentSource(
            IntStream.range(0, lines.length).mapToObj(index -> new SourceLine(FILE, index + 1, lines[index])).toList()
        );
    }
}
