package eu.ciechanowiec.adocent.rule.convention;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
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

class DateFormatTest {

    @Test
    @SneakyThrows
    void preservesAnExactDeclaredNameWithoutExemptingTheSameDateOutsideIt(@TempDir Path workspace) {
        Path input = workspace.resolve("notes.adoc");
        String name = "Release 2028-08-31";
        Files.writeString(input, "= Notes\n\nRead " + name + ".\n\nIt opens on 2028-08-31.\n");
        ProjectRepository repository = new ProjectRepository(workspace);
        ParsedDocument document = new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
        List<Finding> found = new DateFormat(new Vocabulary(Set.of(name))).findings(document);
        assertEquals(1, found.size());
        assertEquals(5, found.getFirst().span().startLine());
    }

    @Test
    void preservesLocallyEvidencedInlineQuotesButKeepsAuthoredDateChecks(@TempDir Path workspace) {
        String body = """
            The notice says "issued on 2028-08-31".

            [quote]
            ____
            The record was issued on 2028-08-31.
            ____

            The authored deadline is 2028-08-31.""";
        List<Finding> found = findings(workspace, body, Language.ENGLISH);
        assertEquals(1, found.size());
        assertEquals(10, found.getFirst().span().startLine());
    }

    @Test
    @SneakyThrows
    void acceptsAnEmptyDocument(@TempDir Path workspace) {
        Path file = workspace.resolve("empty.adoc");
        Files.writeString(file, "");
        ProjectRepository repository = new ProjectRepository(workspace);
        ParsedDocument document = new DocumentParse(repository, repository.required(file), Language.ENGLISH).parsed();
        assertEquals(List.of(), new DateFormat().findings(document));
    }

    @Test
    void preservesTitlesBeginningWithADate(@TempDir Path workspace) {
        assertEquals(
            List.of(), findings(
                workspace,
                """
                    The 2028-08-31 Notice accompanies the 2028-08-31 Detailed Notice.

                    [[sources]]
                    == Sources

                    . [[notice,2028-08-31 Notice]]_2028-08-31 Notice_
                    [horizontal.source-fields]
                    Title:: 2028-08-31 Detailed Notice
                    Type:: Report
                    Not archived:: paper copy
                    """, Language.ENGLISH
            )
        );
    }

    @Test
    void doesNotExemptProseDatesBecauseATitleContainsOnlyADate(@TempDir Path workspace) {
        assertEquals(
            1, findings(
                workspace,
                """
                    The exhibition opens on 2028-08-31.

                    [[sources]]
                    == Sources

                    . [[notice,2028-08-31]]_2028-08-31_
                    [horizontal.source-fields]
                    Type:: Report
                    Not archived:: paper copy
                    """, Language.ENGLISH
            ).size()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The exhibition opens on 31 August 2028.", "The exhibition opens in August 2028.",
            "The exhibition opens in 2028.", "The price list 2028 shows the rates.",
            "Versions 7.4.25 and 2.3.15 are available.",
            "Read release_2028-08-31 and 2028-08-31_export.",
            "[quote]\nThe exhibition opens on 2028-08-31.",
            "[quote]\n--\nThe exhibition opens on 2028-08-31.\n\nIt closes later.\n--",
            "The exhibition runs from 1 to 30 August 2028.",
            "The exhibition runs from 31 August to 2 September 2028.",
            "The exhibition opens on 31\nAugust 2028.", "The exhibition opens on 31 August\n2028.",
            "See `2028-08-31`, +2028-08-31+, and https://example.invalid/2028-08-31.",
            "Read 2028-08-31.csv and report-2028-08-31.txt.",
            "The record states the date.footnote:date[<<source>>, p. 1: \"+due on 2028-08-31+\".]",
            "[quote]\n____\nThe exhibition opens on 2028-08-31.\n____",
            "----\nThe exhibition opens on 2028-08-31.\n----",
            "....\n2028-08-31\n....", ":release-date: 2028-08-31",
            "// The exhibition opens on 2028-08-31.", "The samples measured 5.2 and 12.7 mm."
        }
    )
    void acceptsNamedMonthsAndPreservesLiteralContexts(String text, @TempDir Path workspace) {
        assertEquals(List.of(), findings(workspace, text, Language.ENGLISH), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "2028-08-31", "_2028-08-31_", "*2028-08-31*", "__2028-08-31__", "_31 Aug 2028_", "2028-08", "31/08/2028",
            "08/31/2028", "31.08.2028", "2028/08/31",
            "31 Aug 2028", "31 Aug. 2028", "31 August 28", "August 31, 2028", "August 31 2028",
            "31st August 2028", "01 August 2028", "31 august 2028", "Aug 2028", "August 28",
            "01\nAugust 2028", "31\nAug 2028", "2028-08-31T17:00:00Z"
        }
    )
    void reportsOneFindingForEachNonconformingDate(String date, @TempDir Path workspace) {
        assertEquals(1, findings(workspace, "The exhibition opens on " + date + ".", Language.ENGLISH).size(), date);
    }

    @Test
    void ignoresQuoteDirectivesShownInsideListings(@TempDir Path workspace) {
        assertEquals(
            1, findings(
                workspace,
                "----\n[quote]\n----\nThe exhibition opens on 2028-08-31.", Language.ENGLISH
            ).size()
        );
    }

    @Test
    void checksHeadingsCaptionsAndCells(@TempDir Path workspace) {
        assertEquals(
            3, findings(
                workspace,
                """
                    == Events on 2028-08-31

                    .Attendance on 2028-08-31
                    |===
                    |Day |2028-08-31
                    |===
                    """, Language.ENGLISH
            ).size()
        );
    }

    @Test
    void leavesTypedFieldsToTheirOwnerAndPreservesTitles(@TempDir Path workspace) {
        assertEquals(
            2, findings(
                workspace,
                """
                    The _Report of 2028-08-31_ describes the findings.

                    [[sources]]
                    == Sources

                    . [[report,Report of 2028-08-31]]_Report of 2028-08-31_
                    [horizontal.source-fields]
                    Title:: Report of 2028-08-31
                    Type:: Report
                    Date:: 2028-08-31
                    Status:: final, published 2028-08-31
                    Period covered:: from 2028-08-01 to 31 August 2028
                    Not archived:: paper copy
                    """, Language.ENGLISH
            ).size()
        );
    }

    @Test
    @SneakyThrows
    void preservesLocationsInIncludedFiles(@TempDir Path workspace) {
        Files.writeString(workspace.resolve("detail.adoc"), "The exhibition opens on\n31 Aug 2028.\n");
        Finding found = findings(workspace, "include::detail.adoc[]", Language.ENGLISH).getFirst();
        assertEquals("detail.adoc", found.span().path().getFileName().toString());
        assertEquals(2, found.span().startLine());
        assertEquals(1, found.span().startColumn());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Termin przypada na 17 stycznia 2028 r.", "Termin przypada na 17 lutego 2028 r.",
            "Termin przypada na 17 marca 2028 r.", "Termin przypada na 17 kwietnia 2028 r.",
            "Termin przypada na 17 maja 2028 r.", "Termin przypada na 17 czerwca 2028 r.",
            "Termin przypada na 17 lipca 2028 r.", "Termin przypada na 17 sierpnia 2028 r.",
            "Termin przypada na 17 września 2028 r.", "Termin przypada na 17 października 2028 r.",
            "Termin przypada na 17 listopada 2028 r.", "Termin przypada na 17 grudnia 2028 r.",
            "Termin przypada na 31 sierpnia 2028 r.", "Termin przypada na 31 sierpnia 2028 r., a nie później.",
            "W sierpniu 2028 r. muzeum będzie zamknięte.", "Przed sierpniem 2028 r. muzeum będzie otwarte.",
            "Od sierpnia 2028 r. zmieni się cena.", "Plan na sierpień 2028 r. jest gotowy.",
            "Plan obejmuje 2027 i 2028 r.", "Termin: od 1 do 30 sierpnia 2028 r.",
            "Termin: od 31 sierpnia do 2 września 2028 r.", "Termin: 31\nsierpnia 2028 r.",
            "Dane: `2028-08-31`, https://example.invalid/2028-08-31.",
            "[quote]\n____\nTermin: 2028-08-31.\n____", "== Sierpień 2028 r."
        }
    )
    void acceptsPolishMonthNamesAndGrammar(String text, @TempDir Path workspace) {
        assertEquals(List.of(), findings(workspace, text, Language.POLISH), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "2028-08-31", "2028-08", "31.08.2028", "31/08/2028", "31 sierpień 2028 r.",
            "31 Sierpnia 2028", "31 sierpnia 28", "01 sierpnia 2028 r.", "31 VIII 2028",
            "31 sie 2028", "31 August 2028", "31. sierpnia 2028 r.", "sierpień 31, 2028"
        }
    )
    void rejectsNonconformingPolishDates(String date, @TempDir Path workspace) {
        assertEquals(1, findings(workspace, "Termin: " + date + ".", Language.POLISH).size(), date);
    }

    @SneakyThrows
    private static List<Finding> findings(Path workspace, String text, Language language) {
        Path file = workspace.resolve("dates.adoc");
        Files.writeString(file, "= Dates\n\n" + text + "\n");
        ProjectRepository repository = new ProjectRepository(workspace);
        ParsedDocument document = new DocumentParse(repository, repository.required(file), language).parsed();
        return new DateFormat().findings(document);
    }
}
