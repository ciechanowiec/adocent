package eu.ciechanowiec.adocent.languagetool.scenario.spelling;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.LanguageToolMessage;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.languagetool.LanguageToolFinding;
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
 * A file name, path, option or identifier written as prose, reported once with the advice to set it
 * in monospace, and a period inside such a name or in an abbreviation read as no sentence end.
 */
class TechnicalLiteralSpellingTest {

    private static final String SPACING = "SENTENCE_WHITESPACE";

    private static final char SOFT_HYPHEN = 0x00AD;

    private static final WordingCatalog WORDING = WordingCatalog.carried();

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
            List.of(literal + " " + WORDING.formatted(LanguageToolMessage.TECHNICAL_LITERAL, language, literal)),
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
        String monospace = WORDING.formatted(LanguageToolMessage.TECHNICAL_LITERAL, language, word);
        assertTrue(said.stream().noneMatch(spelled -> spelled.message().equals(monospace)));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|The key is HKEY_LOCAL_MACHINE\\SOFTWARE\\Fakturix Software Inc\\Fakturix\\Admin on each host.|"
                + "HKEY_LOCAL_MACHINE\\SOFTWARE\\Fakturix Software Inc\\Fakturix\\Admin",
            "ENGLISH|The key is HKEY_LOCAL_MACHINE\\SOFTWARE\\Fak" + SOFT_HYPHEN + "turix\\Admin on each host.|"
                + "HKEY_LOCAL_MACHINE\\SOFTWARE\\Fakturix\\Admin",
            "ENGLISH|The key is HKEY_LOCAL_MACHINE\\SOFTWARE\\Fakturix++\\[++version++]\\++Admin on each host.|"
                + "HKEY_LOCAL_MACHINE\\SOFTWARE\\Fakturix\\[version]\\Admin",
            "POLISH|Klucz to HKEY_LOCAL_MACHINE\\SOFTWARE\\Fakturix Software SA\\Fakturix\\Admin na każdym komputerze.|"
                + "HKEY_LOCAL_MACHINE\\SOFTWARE\\Fakturix Software SA\\Fakturix\\Admin",
            "POLISH|Klucz to HKEY_LOCAL_MACHINE\\SOFTWARE\\Fak" + SOFT_HYPHEN + "turix\\Admin na każdym komputerze.|"
                + "HKEY_LOCAL_MACHINE\\SOFTWARE\\Fakturix\\Admin",
            "POLISH|Klucz to HKEY_LOCAL_MACHINE\\SOFTWARE\\Fakturix++\\[++wersja++]\\++Admin na każdym komputerze.|"
                + "HKEY_LOCAL_MACHINE\\SOFTWARE\\Fakturix\\[wersja]\\Admin"
        }
    )
    void showsAPathWithANamedPartOrAPlaceholderWhole(Language language, String body, String literal) {
        assertEquals(
            List.of(WORDING.formatted(LanguageToolMessage.TECHNICAL_LITERAL, language, literal)), this.messages(
                language, body
            )
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|Copy \\Fakturix\\Data and Fakturix\\Logs today.|\\Fakturix\\Data|Fakturix\\Logs",
            "ENGLISH|Copy \\Fakturix\\Data to \\Fakturix\\Logs today.|\\Fakturix\\Data|\\Fakturix\\Logs",
            "POLISH|Skopiuj \\Fakturix\\Dane oraz Fakturix\\Logi dzisiaj.|\\Fakturix\\Dane|Fakturix\\Logi",
            "POLISH|Skopiuj \\Fakturix\\Dane do \\Fakturix\\Logi dzisiaj.|\\Fakturix\\Dane|\\Fakturix\\Logi"
        }
    )
    void keepsTwoPathsApartAcrossProse(Language language, String body, String first, String second) {
        assertEquals(
            List.of(
                WORDING.formatted(LanguageToolMessage.TECHNICAL_LITERAL, language, first),
                WORDING.formatted(LanguageToolMessage.TECHNICAL_LITERAL, language, second)
            ), this.messages(language, body)
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|Open /home/documentaion/fakturix.txt first.|/home/documentaion/fakturix.txt|documentaion"
                + "=documentation",
            "ENGLISH|Open /home/Fakturix/Recieved/fakturix.txt first.|/home/Fakturix/Recieved/fakturix.txt|Recieved"
                + "=Received",
            "POLISH|Otwórz /home/dokumetacja/fakturix.txt teraz.|/home/dokumetacja/fakturix.txt|dokumetacja"
                + "=dokumentacja",
            "POLISH|Otwórz /home/Fakturix/Odebrane/Dokuenty/fakturix.txt teraz.|"
                + "/home/Fakturix/Odebrane/Dokuenty/fakturix.txt|Dokuenty=Dokumenty"
        }
    )
    void namesAMisspelledWordInsideALiteral(Language language, String body, String literal, String correction) {
        int equals = correction.indexOf('=');
        String typo = correction.substring(0, equals);
        String fix = correction.substring(equals + 1);
        assertEquals(
            List.of(
                WORDING.formatted(LanguageToolMessage.TECHNICAL_LITERAL, language, literal) + "; "
                    + WORDING.formatted(LanguageToolMessage.LITERAL_TYPO, language, typo, fix)
            ),
            this.messages(language, body)
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|Open /home/faktura/fakturix.txt first.|/home/faktura/fakturix.txt",
            "ENGLISH|Open /opt/javascript/fakturix.js first.|/opt/javascript/fakturix.js",
            "ENGLISH|Open /home/cnfg/fakturix.txt first.|/home/cnfg/fakturix.txt",
            "ENGLISH|Open /home/recipt/fakturix.txt first.|/home/recipt/fakturix.txt",
            "ENGLISH|Open /opt/setupfile/fakturix.txt first.|/opt/setupfile/fakturix.txt",
            "POLISH|Otwórz /home/server/fakturix.txt teraz.|/home/server/fakturix.txt",
            "POLISH|Otwórz /home/Platnik/fakturix.txt teraz.|/home/Platnik/fakturix.txt",
            "POLISH|Otwórz /home/kofig/fakturix.txt teraz.|/home/kofig/fakturix.txt",
            "POLISH|Otwórz /home/fakura/fakturix.txt teraz.|/home/fakura/fakturix.txt",
            "POLISH|Otwórz /opt/dasetup/fakturix.txt teraz.|/opt/dasetup/fakturix.txt"
        }
    )
    void namesNoMisspellingForAForeignShortOrRecasedPiece(Language language, String body, String literal) {
        assertEquals(
            List.of(WORDING.formatted(LanguageToolMessage.TECHNICAL_LITERAL, language, literal)), this.messages(
                language, body
            )
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|The key is HKEY_LOCAL_MACHINE\\SOFTWARE\\Fakturix++\\[++verzion++]\\++Admin on each host.|verzion",
            "POLISH|Klucz to HKEY_LOCAL_MACHINE\\SOFTWARE\\Fakturix++\\[++wersjja++]\\++Admin na każdym"
                + " komputerze.|wersjja"
        }
    )
    void keepsTheMisspellingOfAWordInAPlaceholder(Language language, String body, String word) {
        List<Said> said = this.said(language, body).stream().filter(Said::spelling).toList();
        assertEquals(2, said.size(), said.toString());
        assertEquals(word, said.getLast().word());
        assertTrue(
            said.getFirst().message().startsWith(language == Language.POLISH ? "Zapisz literał" : "Set the technical")
        );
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

    private List<String> messages(Language language, String body) {
        return this.said(language, body).stream().filter(Said::spelling).map(Said::message).toList();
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
