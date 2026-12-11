package eu.ciechanowiec.adocent.rule.markup.inline;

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
import java.util.stream.IntStream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The later words of a paragraph header are read for an ordinary word written with a capital.
 *
 * <p>The dictionaries read many ordinary words as possible names too, such as {@code Point},
 * {@code Rules} and {@code Reguły}, so a name reading alone keeps no capital. A word known only as a
 * name, a spelling the document's prose capitalizes by choice, and a word beside either of those keep
 * theirs.
 */
class ParagraphHeaderWordsTest {

    private static final ParagraphHeaderCase CASING = new ParagraphHeaderCase(new Vocabulary(Set.of()));

    private static final String ENGLISH_BODY = "\n+\nThe body follows.\n. Another paragraph.";

    private static final String POLISH_BODY = "\n+\nSerwer zapisuje plik.\n. Kolejny akapit.";

    private static final String REPRODUCTION = """
        = Header Case Reproduction

        == Examples

        . *Mount Point*
        +
        The server stores a file.
        . *Script Extension*
        +
        The script renders a page.
        . *Request Extension*
        +
        The request selects a format.
        . *Payment Rules*
        +
        The customer pays the invoice.
        """;

    @Test
    @SneakyThrows
    void reportsEveryHeaderOfTheReproduction(@TempDir Path root) {
        Path file = root.resolve("document.adoc");
        Files.writeString(file, REPRODUCTION);
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(repository, repository.required(file), Language.ENGLISH).parsed();
        List<String> lines = REPRODUCTION.lines().toList();
        assertEquals(
            IntStream.range(0, lines.size()).filter(index -> lines.get(index).startsWith(". *"))
                .mapToObj(index -> index + 1).toList(),
            CASING.findings(document).stream().map(finding -> finding.span().startLine()).toList()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Mount point", "Script extension", "Request extension", "Payment rules", "Travel to London",
            "Access to New York", "Climbing Mount Everest", "Office in Hong Kong", "Walk across London Bridge"}
    )
    void acceptsSentenceCaseAndNames(String header, @TempDir Path root) {
        assertEquals(List.of(), raised(root, ". *" + header + "*" + ENGLISH_BODY, Language.ENGLISH));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {"[[mount-point]]*Mount Point*|1", "[[mount-point]]*Mount point*|0",
            "[#payment-rules]*Payment Rules*|1", "[#payment-rules]*Payment rules*|0"}
    )
    void readsTheHeaderAfterAnInlineAnchor(String header, int expected, @TempDir Path root) {
        assertEquals(expected, raised(root, ". " + header + ENGLISH_BODY, Language.ENGLISH).size());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "The team travels in spring.|1",
            "The office in Turkey opens in spring.|0",
            "The label \"in Turkey\" names the office.|1",
            "The office _in Turkey_ opens in spring.|1",
            "== Office in Turkey|1"
        }
    )
    void keepsACapitalTheProseOfTheDocumentChose(String prose, int expected, @TempDir Path root) {
        String body = prose + "\n\n. *Visit to Turkey*" + ENGLISH_BODY;
        assertEquals(expected, raised(root, body, Language.ENGLISH).size());
    }

    @Test
    void doesNotLetAHeaderVouchForItsOwnCapital(@TempDir Path root) {
        assertEquals(1, raised(root, ". *Exceptions to Rules*" + ENGLISH_BODY, Language.ENGLISH).size());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Wyjątki od Reguły|Klient opłaca fakturę.|1",
            "Płatności i Zasady|Klient opłaca fakturę.|1",
            "Wyjątki od reguły|Klient opłaca fakturę.|0",
            "Podróż do Londynu|Klient opłaca fakturę.|0",
            "Oddział w Warszawie|Klient opłaca fakturę.|1",
            "Oddział w Warszawie|Biuro w Warszawie działa od rana.|0"
        }
    )
    void readsPolishHeadersTheSameWay(String header, String prose, int expected, @TempDir Path root) {
        String body = prose + "\n\n. *" + header + "*" + POLISH_BODY;
        assertEquals(expected, raised(root, body, Language.POLISH).size());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|TASK-42: Storage policy|1", "POLISH|TASK-42: Porządkowanie danych|1",
            "ENGLISH|TASK-42: storage policy|0", "POLISH|TASK-42: porządkowanie danych|0"
        }
    )
    void keepsParagraphHeadersOutsideTheHeadingLabelConvention(
        Language language, String header, int expected, @TempDir Path root
    ) {
        String body = language == Language.ENGLISH ? ENGLISH_BODY : POLISH_BODY;
        assertEquals(expected, raised(root, ". *" + header + "*" + body, language).size());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|Norway E-Filing Gateway|1", "ENGLISH|Norway e-filing gateway|0",
            "ENGLISH|Norway JavaScript gateway|0",
            "POLISH|Warszawa E-Faktury Portal|1", "POLISH|Warszawa e-faktury portal|0",
            "POLISH|Warszawa JavaScript portal|0"
        }
    )
    void readsATitleCasedCompoundAsAnOrdinaryWord(
        Language language, String header, int expected, @TempDir Path root
    ) {
        String body = language == Language.ENGLISH ? ENGLISH_BODY : POLISH_BODY;
        assertEquals(expected, raised(root, ". *" + header + "*" + body, language).size());
    }

    @SneakyThrows
    private static List<Finding> raised(Path root, String body, Language language) {
        Path file = root.resolve("document.adoc");
        Files.writeString(file, "= Title\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return CASING.findings(new DocumentParse(repository, repository.required(file), language).parsed());
    }
}
