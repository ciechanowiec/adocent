package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.CitationBibliographyMessage;
import eu.ciechanowiec.adocent.facts.FindingWording;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Where the bibliography stands: directly before the section about the document, which closes it.
 *
 * <p>The closing section is named by the heading its configured fragment opens with, and every heading
 * after that one belongs to the closing section rather than to the bibliography. A section after the
 * bibliography is reported with the place it belongs in, and so is a bibliography written after the
 * closing section. A configuration that blanks the fragment out leaves the bibliography to close the
 * document itself.
 */
@ParameterizedClass
@EnumSource(Language.class)
class BibliographyPlacementTest {

    private static final String ABOUT = "About the Document";

    private static final String COLOPHON = "Colophon";

    private static final String ENTRY = """
        [[sources]]
        == Sources

        . [[record,Record]]_Record_
        [horizontal.source-fields]
        Title:: Record
        Request of:: 20 September 2026
        By:: email
        """;

    private static final Map<String, String> SECTIONS = Map.of(
        "SOURCES", ENTRY,
        "ABOUT", "== About the Document\n\n. The document is written in AsciiDoc.\n+\nIt is linted.\n",
        "COLOPHON", "== Colophon\n\n. The document is written in AsciiDoc.\n",
        "COMMANDS", "=== Commands\n\nRun the lint command.\n"
    );

    private final Language language;

    BibliographyPlacementTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            SOURCES ABOUT|''
            SOURCES ABOUT COMMANDS|''
            SOURCES ABOUT LATER|''
            ABOUT SOURCES|DISPLACED
            SOURCES LATER ABOUT|BETWEEN
            SOURCES LATER|TRAILING
            """
    )
    void keepsTheBibliographyDirectlyBeforeTheSectionAboutTheDocument(
        String order, String expected, @TempDir Path root
    ) {
        assertEquals(
            messages(expected, ABOUT),
            new CitationWorkspace(root, this.language).raised(
                ordered(order), CitationWorkspace.bibliography(this.language)
            )
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            SOURCES COLOPHON|''
            COLOPHON SOURCES|DISPLACED
            SOURCES ABOUT COLOPHON|BETWEEN
            """
    )
    void namesTheConfiguredHeadingOfTheClosingSection(String order, String expected, @TempDir Path root) {
        String yaml = "document:\n  about: |-\n    == Colophon\n\n    . The document is written in AsciiDoc.\n";
        assertEquals(
            messages(expected, COLOPHON),
            new CitationWorkspace(root, this.language).raised(
                ordered(order), CitationWorkspace.bibliography(this.language, yaml)
            )
        );
    }

    @Test
    void closesTheDocumentWithTheBibliographyWhenNoClosingSectionIsConfigured(@TempDir Path root) {
        BibliographyFormat blanked = CitationWorkspace.bibliography(this.language, "document:\n  about: \"\"\n");
        CitationWorkspace workspace = new CitationWorkspace(root, this.language);
        assertEquals(List.of(), workspace.raised(ordered("ABOUT SOURCES"), blanked));
        assertEquals(
            List.of(this.said(CitationBibliographyMessage.TRAILING_SECTION)), workspace.raised(
                ordered("SOURCES ABOUT"), blanked
            )
        );
    }

    private List<String> messages(String expected, String heading) {
        Map<String, String> named = Map.of(
            "DISPLACED", this.said(CitationBibliographyMessage.DISPLACED_BIBLIOGRAPHY, heading),
            "BETWEEN", this.said(CitationBibliographyMessage.SECTION_BETWEEN, heading)
        );
        String trailing = this.said(CitationBibliographyMessage.TRAILING_SECTION);
        return Stream.of(expected).filter(name -> !name.isEmpty()).map(name -> named.getOrDefault(name, trailing))
            .toList();
    }

    private static String ordered(String order) {
        String sections = Arrays.stream(order.split(" "))
            .map(part -> SECTIONS.getOrDefault(part, "== Appendix\n\nThe appendix lists the tables.\n"))
            .collect(Collectors.joining("\n"));
        return "= Storage Notes\n\n== Retention\n\nThe retention period is 90 calendar days.\n\n" + sections;
    }

    private String said(FindingWording message, Object... arguments) {
        return WordingCatalog.carried().formatted(message, this.language, arguments);
    }
}
