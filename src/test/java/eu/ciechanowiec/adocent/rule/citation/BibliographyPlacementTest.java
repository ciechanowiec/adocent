package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.CitationBibliographyMessage;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Where the bibliography stands: as the document's final section.
 *
 * <p>Every section, the section about the document included, stands before the bibliography. Each
 * heading written after it is reported once, and the lines of a section written after it belong to
 * that section rather than to the bibliography, so none of them is reported as a stray bibliography
 * line.
 */
@ParameterizedClass
@EnumSource(Language.class)
class BibliographyPlacementTest {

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
        "COMMANDS", "=== Commands\n\nRun the lint command.\n"
    );

    private final Language language;

    BibliographyPlacementTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            SOURCES|0
            ABOUT SOURCES|0
            LATER ABOUT SOURCES|0
            ABOUT COMMANDS SOURCES|0
            SOURCES ABOUT|1
            SOURCES LATER|1
            SOURCES LATER ABOUT|2
            SOURCES ABOUT COMMANDS|2
            """
    )
    void reportsEachHeadingWrittenAfterTheBibliography(String order, int trailing, @TempDir Path root) {
        assertEquals(
            Collections.nCopies(
                trailing, WordingCatalog.carried().text(CitationBibliographyMessage.TRAILING_SECTION, this.language)
            ),
            new CitationWorkspace(root, this.language).raised(ordered(order), new BibliographyFormat())
        );
    }

    private static String ordered(String order) {
        String sections = Arrays.stream(order.split(" "))
            .map(part -> SECTIONS.getOrDefault(part, "== Appendix\n\nThe appendix lists the tables.\n"))
            .collect(Collectors.joining("\n"));
        return "= Storage Notes\n\n== Retention\n\nThe retention period is 90 calendar days.\n\n" + sections;
    }
}
