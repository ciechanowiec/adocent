package eu.ciechanowiec.adocent.rule.structure.heading;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * A section heading ends in no punctuation mark, except a question mark reported elsewhere.
 */
class HeadingPunctuationTest {

    private static final String ELLIPSIS = Character.toString(0x2026);

    private static final HeadingPunctuation RULE = new HeadingPunctuation(
        new Vocabulary(Set.of("Yahoo!", "Acme Inc."))
    );

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|Connection Pooling.|a period|22-22",
            "ENGLISH|You can claim a discount if:|a colon|31-31",
            "ENGLISH|Pooling;|a semicolon|11-11",
            "ENGLISH|Pooling,|a comma|11-11",
            "ENGLISH|Pooling Is Back!|an exclamation mark|19-19",
            "ENGLISH|Pooling and More...|an ellipsis|20-22",
            "ENGLISH|Pooling and More<ellipsis>|an ellipsis|20-20",
            "ENGLISH|Options for `cache`:|a colon|23-23",
            "POLISH|Możesz skorzystać ze zniżki, jeśli:|dwukropkiem|38-38",
            "POLISH|Pula połączeń.|kropką|17-17",
            "POLISH|Pula połączeń;|średnikiem|17-17",
            "POLISH|Pula połączeń,|przecinkiem|17-17",
            "POLISH|Pula wraca!|wykrzyknikiem|14-14",
            "POLISH|Pula połączeń i inne...|wielokropkiem|24-26",
            "POLISH|Opcje dla `cache`:|dwukropkiem|21-21"
        }
    )
    void reportsTheClosingMark(Language language, String heading, String mark, String columns) {
        List<Finding> found = findings(this.root, language, heading);
        assertEquals(1, found.size(), found.toString());
        assertEquals(
            columns, found.getFirst().span().startColumn() + "-" + found.getFirst().span().endColumn()
        );
        assertEquals(Optional.of(""), found.getFirst().replacement());
        assertEquals(
            Language.ENGLISH == language
                ? "Heading ends in " + mark + ", where a heading names a topic instead of stating a sentence"
                : "Nagłówek kończy się " + mark + "; nagłówek nazywa temat, a nie jest zdaniem",
            found.getFirst().message()
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|Connection Pooling",
            "ENGLISH|Can I Pool Connections?",
            "ENGLISH|Accounts at Yahoo!",
            "ENGLISH|Contracts with Acme Inc.",
            "ENGLISH|The \"`Save`\" Button",
            "ENGLISH|The Option `cache:`",
            "ENGLISH|Open menu:File[Save]",
            "ENGLISH|Release 2.1",
            "POLISH|Pula połączeń",
            "POLISH|Czy mogę łączyć pule?",
            "POLISH|Konta w Yahoo!",
            "POLISH|Umowy z Acme Inc.",
            "POLISH|Przycisk \"`Zapisz`\"",
            "POLISH|Opcja `cache:`",
            "POLISH|Otwórz menu:Plik[Zapisz]",
            "POLISH|Wersja 2.1",
            "ENGLISH|Salt &amp;",
            "POLISH|Sól &amp;"
        }
    )
    void leavesHeadingsWithoutAReportedMark(Language language, String heading) {
        assertEquals(List.of(), findings(this.root, language, heading));
    }

    /*
     * A title written over a run of hyphens is a heading when the run is within one character of the
     * length of the title, and the line over a run of any other length is a paragraph above a listing.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|Connection Pooling.|0|1", "ENGLISH|Connection Pooling.|-1|1", "ENGLISH|Connection Pooling.|1|1",
            "ENGLISH|Connection Pooling|0|0", "ENGLISH|Connection Pooling.|2|0", "ENGLISH|Connection Pooling.|-2|0",
            "POLISH|Pula połączeń.|0|1", "POLISH|Pula połączeń.|-1|1", "POLISH|Pula połączeń.|1|1",
            "POLISH|Pula połączeń|0|0", "POLISH|Pula połączeń.|2|0", "POLISH|Pula połączeń.|-2|0"
        }
    )
    void readsATitleWrittenOverAnUnderlineAsAHeading(Language language, String heading, int longer, int expected) {
        List<Finding> found = underlined(this.root, language, heading, longer);
        assertEquals(expected, found.size(), heading + " " + longer);
        found.forEach(finding -> assertEquals(heading.length(), finding.span().startColumn()));
    }

    /*
     * The run of equals signs under a document title written on two lines is the title's underline
     * rather than the opening of an example block, so a section after it stands outside every block.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"ENGLISH|Release Notes|Connection Pooling.", "POLISH|Notatki|Pula połączeń."})
    @SneakyThrows
    void readsTheSectionsUnderADocumentTitleWrittenOverAnUnderline(Language language, String title, String heading) {
        Path input = this.root.resolve("notes.adoc");
        Files.writeString(input, title + "\n" + "=".repeat(title.length()) + "\n\n== " + heading + "\n\nThe body.\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        assertEquals(
            1, RULE.findings(new DocumentParse(repository, repository.required(input), language).parsed()).size()
        );
    }

    @SneakyThrows
    private static List<Finding> underlined(Path root, Language language, String heading, int longer) {
        Path input = root.resolve("notes.adoc");
        Files.writeString(
            input, "= Notes\n\n" + heading + "\n" + "-".repeat(heading.length() + longer) + "\n\nThe body follows.\n"
        );
        ProjectRepository repository = new ProjectRepository(root);
        return RULE.findings(new DocumentParse(repository, repository.required(input), language).parsed());
    }

    @SneakyThrows
    private static List<Finding> findings(Path root, Language language, String heading) {
        Path input = root.resolve("notes.adoc");
        Files.writeString(
            input, "= Notes\n\n== " + heading.replace("<ellipsis>", ELLIPSIS)
                + "\n\nThe body follows.\n"
        );
        ProjectRepository repository = new ProjectRepository(root);
        return RULE.findings(new DocumentParse(repository, repository.required(input), language).parsed());
    }
}
