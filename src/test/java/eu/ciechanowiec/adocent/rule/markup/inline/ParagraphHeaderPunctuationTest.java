package eu.ciechanowiec.adocent.rule.markup.inline;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.MarkupTextMessage;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * A paragraph header ends in no punctuation mark, except an exclamation mark reported elsewhere.
 */
class ParagraphHeaderPunctuationTest {

    private static final String ELLIPSIS = Character.toString(0x2026);

    private static final ParagraphHeaderCase RULE = new ParagraphHeaderCase(
        new Vocabulary(Set.of("Yahoo!", "Acme Inc."))
    );

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|Traditional deployment era:|a colon|30",
            "ENGLISH|At least one of these must be true:|a colon|38",
            "ENGLISH|Cache invalidation rules.|a period|28",
            "ENGLISH|Lease limits;|a semicolon|16",
            "ENGLISH|Lease limits,|a comma|16",
            "ENGLISH|Do you need a lease?|a question mark|23",
            "ENGLISH|Lease limits and more...|an ellipsis|25",
            "ENGLISH|Lease limits and more<ellipsis>|an ellipsis|25",
            "ENGLISH|Settings for `cache`:|a colon|24",
            "POLISH|Dostępne metody uwierzytelniania:|dwukropkiem|36",
            "POLISH|Chcesz wiedzieć więcej na ten temat?|znakiem zapytania|39",
            "POLISH|Zasady unieważniania pamięci.|kropką|32",
            "POLISH|Limity dzierżaw;|średnikiem|19",
            "POLISH|Limity dzierżaw,|przecinkiem|19",
            "POLISH|Limity dzierżaw i inne...|wielokropkiem|26",
            "POLISH|Ustawienia dla `cache`:|dwukropkiem|26"
        }
    )
    void reportsTheClosingMark(Language language, String header, String mark, int column) {
        List<Finding> found = findings(this.root, language, header);
        assertEquals(1, found.size(), found.toString());
        assertEquals(column, found.getFirst().span().startColumn());
        assertEquals(
            WordingCatalog.carried().formatted(MarkupTextMessage.HEADER_PUNCTUATION, language, mark),
            found.getFirst().message()
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|Traditional deployment era",
            "ENGLISH|Uwaga!",
            "ENGLISH|Accounts at Yahoo!",
            "ENGLISH|Contracts with Acme Inc.",
            "ENGLISH|The \"`Save`\"",
            "ENGLISH|Settings for `cache:`",
            "ENGLISH|Release 2.1",
            "ENGLISH|Limits (optional)",
            "POLISH|Dostępne metody uwierzytelniania",
            "POLISH|Uwaga!",
            "POLISH|Konta w Yahoo!",
            "POLISH|Umowy z Acme Inc.",
            "POLISH|Przycisk \"`Zapisz`\"",
            "POLISH|Ustawienia `cache:`",
            "POLISH|Wersja 2.1",
            "POLISH|Limity (opcjonalne)"
        }
    )
    void leavesHeadersWithoutAReportedMark(Language language, String header) {
        assertEquals(List.of(), findings(this.root, language, header));
    }

    @SneakyThrows
    private static List<Finding> findings(Path root, Language language, String header) {
        Path input = root.resolve("notes.adoc");
        Files.writeString(
            input, "= Notes\n\n. *" + header.replace("<ellipsis>", ELLIPSIS)
                + "*\n+\nThe body follows.\n"
        );
        ProjectRepository repository = new ProjectRepository(root);
        return RULE.findings(new DocumentParse(repository, repository.required(input), language).parsed()).stream()
            .filter(finding -> !finding.message().startsWith("Paragraph header uses sentence case"))
            .toList();
    }
}
