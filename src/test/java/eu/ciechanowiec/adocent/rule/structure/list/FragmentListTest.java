package eu.ciechanowiec.adocent.rule.structure.list;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Where the one period of a fragment list and its nested fragment lists belongs.
 */
class FragmentListTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | The fee includes:%n%n. materials:%n.. paper,%n.. pens,%n. lunch.
            ENGLISH | The fee includes:%n%n. lunch,%n. materials:%n.. paper,%n.. pens.
            ENGLISH | The fee includes:%n%n. materials:%n.. paper,%n.. pens:%n... blue,%n... red,%n. lunch.
            ENGLISH | The fee includes:%n%n. materials:%n.. pens:%n... blue,%n... red,%n.. paper,%n. lunch.
            ENGLISH | The fee includes:%n%n. lunch,%n. materials:%n.. paper,%n.. pens:%n... blue,%n... red.
            POLISH | Opłata obejmuje:%n%n. materiały:%n.. papier,%n.. pióra,%n. obiad.
            POLISH | Opłata obejmuje:%n%n. obiad,%n. materiały:%n.. papier,%n.. pióra.
            POLISH | Opłata obejmuje:%n%n. materiały:%n.. papier,%n.. pióra:%n... niebieskie,%n... czerwone,%n. obiad.
            POLISH | Opłata obejmuje:%n%n. materiały:%n.. pióra:%n... niebieskie,%n... czerwone,%n.. papier,%n. obiad.
            POLISH | Opłata obejmuje:%n%n. obiad,%n. materiały:%n.. papier,%n.. pióra:%n... niebieskie,%n... czerwone.
            """
    )
    void acceptsOnePeriodAtTheEndOfTheWholeList(Language language, String body, @TempDir Path root) {
        assertEquals(List.of(), lines(language, body, root));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | 9 | The fee includes:%n%n. materials:%n.. paper,%n.. pens.%n. lunch.
            ENGLISH | 10 | The fee includes:%n%n. lunch,%n. materials:%n.. paper,%n.. pens,
            ENGLISH | 11 | The fee includes:%n%n. materials:%n.. paper,%n.. pens:%n... blue,%n... red.%n. lunch.
            ENGLISH | 10 | The fee includes:%n%n. materials:%n.. pens:%n... blue,%n... red.%n.. paper,%n. lunch.
            POLISH | 9 | Opłata obejmuje:%n%n. materiały:%n.. papier,%n.. pióra.%n. obiad.
            POLISH | 10 | Opłata obejmuje:%n%n. obiad,%n. materiały:%n.. papier,%n.. pióra,
            POLISH | 11 | Opłata obejmuje:%n%n. materiały:%n.. papier,%n.. pióra:%n... złote,%n... szare.%n. obiad.
            POLISH | 10 | Opłata obejmuje:%n%n. materiały:%n.. pióra:%n... złote,%n... szare.%n.. papier,%n. obiad.
            """
    )
    void reportsTheNestedItemWithTheWrongEnding(Language language, int line, String body, @TempDir Path root) {
        assertEquals(List.of(line), lines(language, body, root));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | . The fee includes:%n.. paper,%n.. pens%s%n. The organizer sends an invoice.
            POLISH | . Opłata obejmuje:%n.. papier,%n.. pióra%s%n. Organizator wysyła fakturę.
            """
    )
    void endsAListNestedInNumberedProseWithAPeriod(Language language, String body, @TempDir Path root) {
        assertEquals(List.of(), lines(language, body.replace("%s", "."), root));
        assertEquals(List.of(7), lines(language, body.replace("%s", ","), root));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | Habits help:%n%n. Walk daily.%n+%nThe routes include:%n+%n.. parks,%n.. forests%s%n. Sleep well.
            POLISH | Pomagają nawyki:%n%n. Spaceruj.%n+%nTrasy obejmują:%n+%n.. parki,%n.. lasy%s%n. Śpij dobrze.
            """
    )
    void endsAListNestedInSentenceItemsWithAPeriod(Language language, String body, @TempDir Path root) {
        assertEquals(List.of(5), lines(language, body.replace("%s", "."), root));
        assertEquals(List.of(5, 12), lines(language, body.replace("%s", ","), root));
    }

    @SneakyThrows
    private static List<Integer> lines(Language language, String body, Path root) {
        Path file = root.resolve("document.adoc");
        Files.writeString(file, "= Title\n\n== Section\n\n" + body.formatted() + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument parsed = new DocumentParse(repository, repository.required(file), language).parsed();
        return new GenuineList(new Vocabulary(Set.of())).findings(parsed).stream().map(Finding::span)
            .map(SourceSpan::startLine).toList();
    }
}
