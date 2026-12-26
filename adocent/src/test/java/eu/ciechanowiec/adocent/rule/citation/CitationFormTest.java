package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.bibliography.CitedItem;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.CitationMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Source items retain mandatory fields while images, fragments and ordinary notes keep their permissions.
 */
@ParameterizedClass
@EnumSource(Language.class)
class CitationFormTest {

    private static final String SOURCES = """

        [[sources]]
        == Sources

        . [[source,Record]]_Record_
        [horizontal.source-fields]
        Type:: Report

        . [[image,Picture]]_Picture_
        [horizontal.source-fields]
        Type:: Image
        """;

    private static final int LONG_QUOTE_REPETITIONS = 1000;

    private static final String END = ".]";

    private static final String ITEM = "<<source>>, line 1: \"+The gate is open.+\"";

    private final Language language;

    CitationFormTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "<<source>>: \"+Open.+\"", "<<source>>, : \"+Open.+\"", "<<source>>,   : \"+Open.+\"",
            "<<source>>, line 1", "<<source>> line 1: \"+Open.+\"", "<<source>>,line 1: \"+Open.+\"",
            "<<source>>, line 1 \"+Open.+\"", "<<source>>, line 1:\"+Open.+\"", "<<image>>, "
        }
    )
    void rejectsMissingLocatorsSeparatorsAndNonImageQuotations(String item, @TempDir Path root) {
        ParsedDocument document = document(root, "The gate is open.footnote:[" + item + END);
        List<Finding> findings = new FootnoteFormat().findings(document);
        assertEquals(1, findings.size());
        assertEquals(3, findings.getFirst().span().startLine());
        assertEquals(
            WordingCatalog.carried().text(CitationMessage.ITEM_FORM, this.language), findings.getFirst().message()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"Open.\"", "+Open.+", "\"++\"", "\"+  +\""})
    void rejectsMissingOrEmptyQuoteDelimiters(String quote, @TempDir Path root) {
        ParsedDocument document = document(root, "The gate is open.footnote:[<<source>>, line 1: " + quote + END);
        assertEquals(1, new QuoteDelimiters().findings(document).size());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "<<image>>, section \"operator<<\"",
            "<<source>>, section \"operator<<\": \"+Open.+\"",
            "<<source>>, 00:01:20: \"+Open.+\"",
            "<<source>>, record.txt:12: \"+Open.+\"",
            "<<image>>, section \"One: More\"",
            "<<image>>, the red region", "<<image>>, label: \"+Open.+\"",
            "<<source>>, line 1: \"+Open.+\"; <<source>>, line 2: \"+The gate.+\"",
            "<<source>>, line 1: \"+Open.+\"; <<image>>, label: \"+The gate.+\""
        }
    )
    void preservesVisualImagesQuotedImagesAndRepeatedSourceItems(String item, @TempDir Path root) {
        ParsedDocument document = document(root, "The gate is open.footnote:[" + item + END);
        assertEquals(List.of(), new FootnoteFormat().findings(document));
        assertEquals(List.of(), new QuoteDelimiters().findings(document));
    }

    @Test
    void preservesAColonInsideAQuotedSectionLocator(@TempDir Path root) {
        String item = "<<source>>, section \"One: More\": \"+Open.+\"";
        ParsedDocument document = document(root, "The gate is open.footnote:[" + item + END);
        assertEquals(List.of(), new QuoteDelimiters().findings(document));
        assertEquals("Open.", new CitedItem(item, 0).quote().orElseThrow());
        assertEquals(List.of(), new FootnoteFormat().findings(document));
    }

    @Test
    void rejectsAMissingSeparatorSpaceAfterAnUnquotedImageItem(@TempDir Path root) {
        String items = "<<image>>, the red region; <<source>>, line 1: \"+Open.+\"";
        ParsedDocument control = document(root, "The gate is open.footnote:[" + items + END);
        assertEquals(List.of(), new FootnoteFormat().findings(control));
        ParsedDocument changed = document(root, "The gate is open.footnote:[" + items.replace("; ", ";") + END);
        assertEquals(1, new FootnoteFormat().findings(changed).size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"<<source>>, section `+<<token>>+`: \"+Open.+\"", "<<image>>, region `+<<token>>+`"})
    void preservesProtectedTechnicalLocators(String item, @TempDir Path root) {
        ParsedDocument document = document(root, "The gate is open.footnote:[" + item + END);
        assertEquals(List.of(), new FootnoteFormat().findings(document));
        assertEquals(List.of(), new QuoteDelimiters().findings(document));
    }

    @Test
    void rejectsSeparateMarkersAcrossWrappedPayloadsButKeepsFragmentsAndOrdinaryNotes(@TempDir Path root) {
        String marker = "footnote:[" + ITEM + END;
        ParsedDocument adjacent = document(root, "The gate is\nopen." + marker + "\n" + marker);
        assertEquals(1, new FootnoteFormat().findings(adjacent).size());
        ParsedDocument fragments = document(root, "The gate" + marker + " is\nopen." + marker);
        assertEquals(List.of(), new FootnoteFormat().findings(fragments));
        ParsedDocument ordinary = document(
            root, "The gate is open." + marker + "footnote:note[Is it open?]footnote:note[]"
        );
        assertEquals(List.of(), new FootnoteFormat().findings(ordinary));
        ParsedDocument code = document(root, "The gate is open." + marker + " `config` " + marker);
        assertEquals(List.of(), new FootnoteFormat().findings(code));
    }

    @Test
    @SneakyThrows
    void checksNamedReuseAgainstExpandedOrderAndReportsTheIncludedOccurrence(@TempDir Path root) {
        Path early = root.resolve("early.adoc");
        Path late = root.resolve("late.adoc");
        String definition = "The gate is open.footnote:gate[" + ITEM + ".]\n";
        String reuse = "The gate is open.footnote:gate[]\n";
        Files.writeString(early, reuse);
        Files.writeString(late, definition);
        String text = "= Notes\n\ninclude::early.adoc[]\n\ninclude::late.adoc[]\n" + SOURCES;
        CitationWorkspace workspace = new CitationWorkspace(root, this.language);
        List<Finding> findings = new FootnoteFormat().findings(workspace.parsed(text));
        assertEquals(1, findings.size());
        assertEquals(Path.of("early.adoc"), findings.getFirst().span().path());
        assertEquals(1, findings.getFirst().span().startLine());
        assertEquals(
            WordingCatalog.carried().formatted(CitationMessage.REUSED_EARLY, this.language, "gate"),
            findings.getFirst().message()
        );
        Files.writeString(early, definition);
        Files.writeString(late, reuse);
        assertEquals(List.of(), new FootnoteFormat().findings(workspace.parsed(text)));
    }

    @Test
    void keepsOrdinaryDefinitionsFromBecomingCitationReuses(@TempDir Path root) {
        ParsedDocument document = document(
            root, "A note.footnote:shared[Is it open?]\n\nAll gates open.footnote:shared[]\n\n"
                + "The gate is open.footnote:shared[" + ITEM + END
        );
        assertEquals(1, new FootnoteFormat().findings(document).size());
        assertEquals(List.of(), new InferencePrefix().findings(document));
    }

    @Test
    void rejectsNativeInvalidOrdinaryReuseWithoutImposingCitationFields(@TempDir Path root) {
        String defined = "First.footnote:note[An ordinary note.] Later.footnote:note[]";
        String forward = "First.footnote:note[] Later.footnote:note[An ordinary note.]";
        assertEquals(List.of(), new FootnoteFormat().findings(document(root, defined)));
        assertEquals(1, new FootnoteFormat().findings(document(root, forward)).size());
        assertEquals(1, new FootnoteFormat().findings(document(root, "First.footnote:note[]")).size());
    }

    @Test
    void readsALongProtectedQuoteWithoutRecursivePatternGrowth() {
        String wording = "The gate is open. ".repeat(LONG_QUOTE_REPETITIONS);
        CitedItem item = new CitedItem("<<source>>, line 1: \"+" + wording + "+\"", 0);
        assertEquals(wording, item.quote().orElseThrow());
    }

    private ParsedDocument document(Path root, String body) {
        return new CitationWorkspace(root, this.language).parsed("= Notes\n\n" + body + "\n" + SOURCES);
    }
}
