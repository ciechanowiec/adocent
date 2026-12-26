package eu.ciechanowiec.adocent.rule.prose.precision;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * How a time word that depends on the day of writing is told from one that doesn't, in English and
 * Polish.
 *
 * <p>Each rejected sentence states a fact with a time word and no reader in reach of it. Each accepted
 * sentence gives a date, uses a word outside the list, addresses the reader within four words of the
 * time word, quotes the time word, or names the future tense.
 */
class RelativeTimeTest {

    private static final RelativeTime RULE = new RelativeTime();

    @TempDir
    private Path root;

    static Stream<Arguments> english() {
        return Stream.of(
            Arguments.of("There is currently not enough evidence to decide.", "currently"),
            Arguments.of("Currently, the office opens at 09:00.", "Currently"),
            Arguments.of("These two systems are the only ones supported for now.", "for now"),
            Arguments.of("Nowadays, most banks offer online accounts.", "Nowadays"),
            Arguments.of("Today, attackers send convincing messages.", "Today"),
            Arguments.of("The custom has survived to this day.", "to this day"),
            Arguments.of("The agency recently changed the form.", "recently"),
            Arguments.of("Use has flattened out in recent years.", "in recent years"),
            Arguments.of("Ozone levels fell in recent decades.", "in recent decades"),
            Arguments.of("At present, the list holds two systems.", "At present"),
            Arguments.of("In the future, this list may grow.", "In the future"),
            Arguments.of("Until recently, the form was printed.", "Until recently"),
            Arguments.of("The agency formerly printed the form.", "formerly"),
            Arguments.of("At the time of writing, the fee is 20 euros.", "At the time of writing"),
            Arguments.of("The fee rose this year.", "this year"),
            Arguments.of("The office is _currently_ closed.", "currently"),
            Arguments.of(". The office is currently closed.", "currently"),
            Arguments.of("|===\n|The office is currently closed.\n|===", "currently"),
            Arguments.of("You open the gate and the pool is currently closed.", "currently"),
            Arguments.of("The pool is currently closed and nobody swims in it for you.", "currently")
        );
    }

    static Stream<String> englishAccepted() {
        return Stream.of(
            "The office has been closed since 3 March 2028.",
            "The installer downloads the latest release.",
            "Run the command in the current directory.",
            "The plan is described in the future tense.",
            "Planned events take the future tenses.",
            "If you're currently using the benefit, keep your receipts.",
            "If you are currently using the benefit, keep your receipts.",
            "Users who recently changed their password sign in again.",
            "The reader currently holding the card signs it.",
            "Check whether your account was recently locked.",
            "The sign says \"`The office is currently closed.`\"",
            "The sign says \"The office is currently closed.\"",
            "Run `currently` to list the jobs.",
            "[quote]\n____\nThe office is currently closed.\n____",
            "----\nThe office is currently closed.\n----",
            "== The office is currently closed",
            "The service is currentlyish closed.",
            "The paper was presented at the conference.",
            "The fee rose in 2026.",
            "The fee rose this yearly.",
            "This form replaces the former one.",
            "The time of writing is recorded in the log."
        );
    }

    static Stream<Arguments> polish() {
        return Stream.of(
            Arguments.of("Obecnie nie ma dość danych, by rozstrzygnąć sprawę.", "Obecnie"),
            Arguments.of("Biuro jest aktualnie zamknięte.", "aktualnie"),
            Arguments.of("Są to jedyne obsługiwane systemy w chwili obecnej.", "w chwili obecnej"),
            Arguments.of("Dzisiaj przestępcy wysyłają przekonujące wiadomości.", "Dzisiaj"),
            Arguments.of("Dziś większość banków prowadzi konta przez internet.", "Dziś"),
            Arguments.of("W obecnych czasach banki prowadzą konta przez internet.", "W obecnych czasach"),
            Arguments.of("Urząd niedawno zmienił formularz.", "niedawno"),
            Arguments.of("Ostatnio liczba wniosków wzrosła.", "Ostatnio"),
            Arguments.of("W przyszłości lista może się wydłużyć.", "W przyszłości"),
            Arguments.of("W ostatnich latach poziom ozonu spadł.", "W ostatnich latach"),
            Arguments.of("Współcześnie banki prowadzą konta przez internet.", "Współcześnie"),
            Arguments.of("Od 1 lutego br. można składać wnioski.", "br."),
            Arguments.of("Do niedawna formularz drukowano.", "Do niedawna"),
            Arguments.of("Dawniej smog definiowano węziej.", "Dawniej"),
            Arguments.of("Jak dotąd metoda zadziałała raz.", "Jak dotąd"),
            Arguments.of("Materiał ma niespotykaną dotąd jakość.", "dotąd"),
            Arguments.of("Koszt w momencie pisania tej pracy wynosi 2 dolary.", "w momencie pisania"),
            Arguments.of("Biuro jest _obecnie_ zamknięte.", "obecnie"),
            Arguments.of(". Biuro jest obecnie zamknięte.", "obecnie"),
            Arguments.of("|===\n|Biuro jest obecnie zamknięte.\n|===", "obecnie"),
            Arguments.of("Otwierasz bramę, a cały basen jest obecnie zamknięty.", "obecnie"),
            Arguments.of("Basen jest obecnie zamknięty, więc nikt w nim nie pływa dla ciebie.", "obecnie")
        );
    }

    static Stream<String> polishAccepted() {
        return Stream.of(
            "Biuro jest zamknięte od 3 marca 2028 r.",
            "Instalator pobiera najnowsze wydanie.",
            "Uruchom polecenie w bieżącym katalogu.",
            "Plan opisano w czasie przyszłym.",
            "Jeśli obecnie pływasz, wyjdź z basenu.",
            "Jeśli obecnie korzystasz ze świadczenia, zachowaj rachunki.",
            "Należy obecnie złożyć wniosek przez internet.",
            "Użytkownicy, którzy niedawno zmienili hasło, logują się ponownie.",
            "Sprawdź, czy twoje konto zostało niedawno zablokowane.",
            "Jeśli ty obecnie trzymasz kartę, podpisz ją.",
            "Konto obecnie przypisane do ciebie wygasa po roku.",
            "Tablica głosi: \"`Biuro jest obecnie zamknięte`\".",
            "Tablica głosi: \"Biuro jest obecnie zamknięte\".",
            "Uruchom `obecnie`, aby wypisać zadania.",
            "[quote]\n____\nBiuro jest obecnie zamknięte.\n____",
            "----\nBiuro jest obecnie zamknięte.\n----",
            "== Biuro jest obecnie zamknięte",
            "Dzisiejsze wydanie jest dostępne w sieci.",
            "Obecność na zebraniu jest obowiązkowa.",
            "Od 1 lutego 2026 r. można składać wnioski.",
            "Brama ma szerokość 3 m, a brak klucza blokuje wejście.",
            "Urząd zmienił formularz niedawnego wniosku.",
            "Moment pisania utrwala dziennik."
        );
    }

    @ParameterizedTest
    @MethodSource("english")
    void reportsAnEnglishRelativeTimeWord(String body, String word) {
        assertReported(RULE.findings(this.parsed(body)), word, body);
    }

    @ParameterizedTest
    @MethodSource("englishAccepted")
    void acceptsEnglishWordingTiedToADateOrTheReader(String body) {
        assertEquals(List.of(), RULE.findings(this.parsed(body)), body);
    }

    @ParameterizedTest
    @MethodSource("polish")
    void reportsAPolishRelativeTimeWord(String body, String word) {
        assertReported(new LanguageText(this.root, Language.POLISH).checked(RULE, body), word, body);
    }

    @ParameterizedTest
    @MethodSource("polishAccepted")
    void acceptsPolishWordingTiedToADateOrTheReader(String body) {
        assertEquals(List.of(), new LanguageText(this.root, Language.POLISH).checked(RULE, body), body);
    }

    private static void assertReported(List<Finding> findings, String word, String body) {
        assertEquals(1, findings.size(), body);
        Finding finding = findings.getFirst();
        assertEquals(
            List.of(true, word.length()),
            List.of(
                finding.message().startsWith("'" + word + "' holds only on the day of writing")
                    || finding.message().startsWith("'" + word + "' ma sens tylko w dniu pisania"),
                finding.span().endColumn() - finding.span().startColumn() + 1
            ),
            body
        );
    }

    @SneakyThrows
    private ParsedDocument parsed(String body) {
        Path input = this.root.resolve("document.adoc");
        Files.writeString(input, "= Times\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
    }
}
