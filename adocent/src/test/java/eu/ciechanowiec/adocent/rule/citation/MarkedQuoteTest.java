package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.bibliography.CitedItem;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.CitationMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A quote marked with its language around the plus signs is a delimited quote of its wording alone.
 */
@ParameterizedClass
@EnumSource(Language.class)
class MarkedQuoteTest {

    private static final String SOURCES = """

        [[sources]]
        == Sources

        . [[source,Record]]_Record_
        [horizontal.source-fields]
        Type:: Report
        """;

    private static final String CLAIM = "The gate is open.footnote:gate[";

    private static final String ITEM = "<<source>>, line 1: ";

    private static final String PLAIN = "<<source>>, line 2: \"+The gate is open.+\"";

    private final Language language;

    private final String role;

    MarkedQuoteTest(Language language) {
        this.language = language;
        this.role = language == Language.ENGLISH ? "[.lang-pl]" : "[.lang-en]";
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Wstęp wolny", "Free admission", "Open; closed", "Open; <<source>>, line 3: closed", "The \"open\" gate",
            "The +\"open\"+ gate", "1 + 1 is 2", "The C++ [x] gate", "Room #5 is open", "The gate\nis open"
        }
    )
    void readsOnlyTheQuotedWordsOfOneItem(String wording, @TempDir Path root) {
        assertEquals(List.of(wording), this.quotes(root, ITEM + this.marked(wording)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Wstęp wolny", "Open; <<source>>, line 3: closed", "The \"open\" gate", "1 + 1 is 2"})
    void readsEveryItemAroundAMarkedQuote(String wording, @TempDir Path root) {
        String marked = ITEM + this.marked(wording);
        String open = "The gate is open.";
        assertEquals(List.of(wording, open), this.quotes(root, marked + "; " + PLAIN));
        assertEquals(List.of(open, wording), this.quotes(root, PLAIN + "; " + marked));
        assertEquals(List.of(wording, wording), this.quotes(root, marked + "; " + marked));
    }

    @Test
    void namesTheCorrectFormOfARoleInsideTheDelimiters(@TempDir Path root) {
        String enclosed = "\"+" + this.role + "#Wstęp wolny#+\"";
        String source = "= Notes\n\n" + CLAIM + PLAIN + "; " + ITEM + enclosed + ".]\n" + SOURCES;
        List<Finding> found = new QuoteDelimiters().findings(this.workspace(root).parsed(source));
        assertEquals(
            List.of(
                WordingCatalog.carried().formatted(
                    CitationMessage.ENCLOSED_ROLE, this.language, this.marked("Wstęp wolny")
                )
            ), found.stream().map(Finding::message).toList()
        );
        assertEquals(source.lines().toList().get(2).indexOf(enclosed) + 1, found.getFirst().span().startColumn());
    }

    @Test
    void keepsARoleTheSourceItselfWritesInsideItsWording(@TempDir Path root) {
        String wording = "Write " + this.role + "#Wstęp wolny# at the gate";
        assertEquals(List.of(wording), this.quotes(root, ITEM + "\"+" + wording + "+\""));
    }

    @ParameterizedTest
    @ValueSource(strings = {"#++#", "#+  +#", "#Open.#", "+Open.+", "#+Open.+"})
    void rejectsAMarkedQuoteWithoutWordingOrDelimiters(String quote, @TempDir Path root) {
        ParsedDocument document = this.document(root, ITEM + "\"" + this.role + quote + "\"");
        assertEquals(1, new QuoteDelimiters().findings(document).size());
    }

    @Test
    void rejectsAMarkedQuoteWithoutItsSeparator(@TempDir Path root) {
        ParsedDocument document = this.document(root, "<<source>>, line 1 " + this.marked("Open."));
        assertEquals(1, new FootnoteFormat().findings(document).size());
    }

    @Test
    void reportsPlusSignsThatReachThePageInsideTheLanguageRole(@TempDir Path root) {
        assertEquals(List.of(), new UnrenderedQuote().findings(this.document(root, ITEM + this.marked("Open."))));
        ParsedDocument spaced = this.document(root, ITEM + this.marked(" Open."));
        assertEquals(1, new UnrenderedQuote().findings(spaced).size());
    }

    private List<String> quotes(Path root, String items) {
        ParsedDocument document = this.document(root, items);
        assertEquals(List.of(), new QuoteDelimiters().findings(document));
        assertEquals(List.of(), new FootnoteFormat().findings(document));
        return new CitationReading(document).citations().getFirst().items().stream()
            .map(CitedItem::quote).flatMap(Optional::stream).toList();
    }

    private String marked(String wording) {
        return "\"" + this.role + "#+" + wording + "+#\"";
    }

    private ParsedDocument document(Path root, String items) {
        return this.workspace(root).parsed("= Notes\n\n" + CLAIM + items + ".]\n" + SOURCES);
    }

    private CitationWorkspace workspace(Path root) {
        return new CitationWorkspace(root, this.language);
    }
}
