package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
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
 * A file name, path, option or identifier written as prose, reported once with the advice to set it
 * in monospace, and a period inside such a name or in an abbreviation read as no sentence end.
 */
class TechnicalLiteralSpellingTest {

    private static final String SPACING = "SENTENCE_WHITESPACE";

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|Run Acme.Billing.Tests\\Invoices\\InvoiceE2ETests.cs before each release.|"
                + "Acme.Billing.Tests\\Invoices\\InvoiceE2ETests.cs",
            "ENGLISH|Set the option irc.server_default.nicks to your names.|irc.server_default.nicks",
            "ENGLISH|Edit /etc/rc.conf as the root user.|/etc/rc.conf",
            "ENGLISH|Open hello.dvi in a viewer.|hello.dvi",
            "ENGLISH|Call /auth/ksef-token with the key.|/auth/ksef-token",
            "ENGLISH|Read the _irc.server.libera.xxx_ option.|irc.server.libera.xxx",
            "POLISH|Uruchom Acme.Billing.Tests\\Faktury\\FakturyE2ETests.cs przed każdym wydaniem.|"
                + "Acme.Billing.Tests\\Faktury\\FakturyE2ETests.cs",
            "POLISH|Ustaw opcję irc.server_default.nicks na swoje nazwy.|irc.server_default.nicks",
            "POLISH|Edytuj plik /etc/rc.conf jako administrator.|/etc/rc.conf",
            "POLISH|Otwórz plik hello.dvi w przeglądarce.|hello.dvi",
            "POLISH|Wyślij żądanie /auth/ksef-token z kluczem.|/auth/ksef-token",
            "POLISH|Zobacz klasę BaseIntegrationTest.java w repozytorium.|BaseIntegrationTest.java"
        }
    )
    void reportsALiteralOnceAndAsksForMonospace(Language language, String body, String literal) {
        assertEquals(
            List.of(literal + " " + "Set the technical literal '%s' in monospace".formatted(literal)),
            this.said(language, body).stream().filter(Said::spelling).map(Said::stated).toList()
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|Run `Acme.Billing.Tests\\Invoices\\InvoiceE2ETests.cs` before each release.",
            "ENGLISH|Edit `/etc/rc.conf` as the root user.",
            "ENGLISH|Read the docs/guide/intro pages first.",
            "POLISH|Uruchom `Acme.Billing.Tests\\Faktury\\FakturyE2ETests.cs` przed każdym wydaniem.",
            "POLISH|Edytuj plik `/etc/rc.conf` jako administrator.",
            "POLISH|Przeczytaj najpierw strony pomoc/przewodnik/wstęp."
        }
    )
    void raisesNothingForALiteralInMonospaceOrOfKnownWords(Language language, String body) {
        assertEquals(List.of(), this.said(language, body).stream().filter(Said::spelling).toList());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|See the FAQ/documentaion page.|documentaion",
            "ENGLISH|The tenant will recieve the lease.|recieve",
            "POLISH|Zobacz stronę FAQ/dokomentacje teraz.|dokomentacje",
            "POLISH|Najemca otrzyma umowe pocztą.|umowe"
        }
    )
    void keepsTheMisspellingOfAWordOutsideALiteral(Language language, String body, String word) {
        List<Said> said = this.said(language, body).stream().filter(Said::spelling).toList();
        assertEquals(List.of(word), said.stream().map(Said::word).toList());
        assertTrue(said.stream().noneMatch(spelled -> spelled.message().startsWith("Set the technical literal")));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "POLISH|Zobacz https://example.org/a[KSeF.Klient.Testy.Rdzen\\E2E^] przed wydaniem.",
            "POLISH|Zobacz https://example.org/b[Dz.U. z 2014 r. poz. 1741^] teraz.",
            "ENGLISH|See https://example.org/a[Acme.Billing.Tests.Core\\E2E^] before each release.",
            "ENGLISH|See https://example.org/b[Cal.R. 8.204^] for the format."
        }
    )
    void readsNoSentenceEndInsideANameOrAnAbbreviation(Language language, String body) {
        assertEquals(
            List.of(), this.said(language, body).stream().filter(spelled -> SPACING.equals(spelled.rule())).toList()
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "POLISH|Zobacz https://example.org/a[zadanie się skończyło.Potem ruszyło^] teraz.",
            "ENGLISH|See https://example.org/a[the job ended.Then it restarted^] today."
        }
    )
    void keepsTheSpaceBetweenTwoSentences(Language language, String body) {
        assertEquals(
            1, this.said(language, body).stream().filter(spelled -> SPACING.equals(spelled.rule())).count()
        );
    }

    @SneakyThrows
    private List<Said> said(Language language, String body) {
        Path file = this.root.resolve("document.adoc");
        String text = (language == Language.POLISH ? "= Dokument" : "= Document") + "\n\n" + body + "\n";
        Files.writeString(file, text);
        ProjectRepository repository = new ProjectRepository(this.root);
        String line = text.lines().toList().get(2);
        return new LanguageToolCheck(
            new DocumentParse(repository, repository.required(file), language).parsed(), new Vocabulary(Set.of())
        ).raised().stream().map(raised -> Said.of(line, raised)).toList();
    }

    private record Said(String word, String message, String rule) {

        static Said of(String line, LanguageToolFinding raised) {
            Finding finding = raised.finding();
            return new Said(
                line.substring(finding.span().startColumn() - 1, finding.span().endColumn()), finding.message(),
                raised.rule().name()
            );
        }

        boolean spelling() {
            return this.rule().startsWith("MORFOLOGIK") || this.rule().startsWith("NIETYPOWA");
        }

        String stated() {
            return this.word() + " " + this.message();
        }
    }
}
