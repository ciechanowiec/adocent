package eu.ciechanowiec.adocent.languagetool.scenario.spelling;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A spelling objection to an unmarked word of the other language asking for a language mark.
 */
class UnmarkedLanguageSpellingTest {

    private static final String FOREIGN_IN_POLISH
        = "Oznacz to obce słowo rolą jego języka, na przykład [.lang-en], albo użyj polskiego terminu.";

    private static final String FOREIGN_IN_ENGLISH
        = "Mark this foreign word with its language, such as [.lang-pl], or use an English term.";

    private static final String POLISH_MISSPELLING = "Wykryto prawdopodobny błąd pisowni";

    private static final String ENGLISH_MISSPELLING = "Possible spelling mistake found.";

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Kontroler tworzy nowy workload w klastrze.|workload",
            "Sidecar uruchamia się przed główną aplikacją.|Sidecar",
            "Zespół omówił harmonogram (schedule) i zadania na kolejny tydzień.|schedule",
            "Wścieklizna (rabies) to choroba wirusowa.|rabies",
            "Termin z łac. brzmi dziś po prostu rabies.|rabies"
        }
    )
    void asksForTheMarkOfTheWordsLanguageInPolishText(String body, String word) {
        assertEquals(List.of(new Said(word, FOREIGN_IN_POLISH, Optional.empty())), this.said(Language.POLISH, body));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Proces działa w kontenerze (ang. container) na węźle.|container|angielskie|en",
            "Wścieklizna (łac. rabies) to choroba wirusowa.|rabies|łacińskie|la",
            "Odra (łac. morbilli) to choroba zakaźna.|morbilli|łacińskie|la",
            "Wodowstręt (łac. https://example.test/lacina[hydrophobia]) to objaw.|hydrophobia|łacińskie|la",
            "Rodziny dostają świadczenie (niem. Kindergeld) co miesiąc.|Kindergeld|niemieckie|de"
        }
    )
    void namesTheLanguageALabelGivesInPolishText(String body, String word, String language, String code) {
        assertEquals(
            List.of(
                new Said(
                    word, "Oznacz to słowo %s rolą [.lang-%s] albo użyj polskiego terminu.".formatted(
                        language, code
                    ),
                    Optional.empty()
                )
            ), this.said(Language.POLISH, body)
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Old texts call a wound by the Latin vulnus instead.|vulnus|Latin|la",
            "Families receive the benefit (German Kindergeld) each month.|Kindergeld|German|de",
            "The tenant is the najemca (Polish najemca) in the lease.|najemca|Polish|pl"
        }
    )
    void namesTheLanguageALabelGivesInEnglishText(String body, String word, String language, String code) {
        assertEquals(
            List.of(word), this.said(Language.ENGLISH, body).stream().map(Said::word).distinct().toList()
        );
        assertEquals(
            "Mark this %s word with [.lang-%s] or use an English term.".formatted(language, code),
            this.said(Language.ENGLISH, body).getLast().message()
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "The lease names the najemca as the payer.|najemca",
            "Each kontener runs one process on the node.|kontener",
            "Umowa states the terms that both parties accept.|Umowa",
            "The form asks for the applicant's wniosek and its date.|wniosek"
        }
    )
    void asksForTheMarkOfTheWordsLanguageInEnglishText(String body, String word) {
        assertEquals(List.of(new Said(word, FOREIGN_IN_ENGLISH, Optional.empty())), this.said(Language.ENGLISH, body));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Kontroler tworzy nowy [.lang-en]#workload# w klastrze.",
            "Proces działa w kontenerze (ang. [.lang-en]_container_) na węźle.",
            "Kontroler tworzy nowe obciążenie w klastrze.",
            "Dane trafiają do poda w klastrze."
        }
    )
    void raisesNothingForMarkedOrSharedWordsInPolishText(String body) {
        assertEquals(List.of(), this.said(Language.POLISH, body));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The lease names the [.lang-pl]#najemca# as the payer.",
            "Each [.lang-pl]_kontener_ runs one process on the node.",
            "The lease names the tenant as the payer.",
            "The data reaches a pod on the node."
        }
    )
    void raisesNothingForMarkedOrSharedWordsInEnglishText(String body) {
        assertEquals(List.of(), this.said(Language.ENGLISH, body));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Badania pokazały, że phisherzy działają szybko.|phisherzy",
            "Kontroler zarządza wieloma workloadami w klastrze.|workloadami",
            "Kontroler zarzadza zadaniami w klastrze.|zarzadza",
            "Na drzwiach wisi napis WARNING dla gości.|WARNING",
            "Otwórz kolumnę µm w raporcie.|µm"
        }
    )
    void keepsTheMisspellingForAWordNeitherDictionaryAcceptsInPolishText(String body, String word) {
        List<Said> said = this.said(Language.POLISH, body);
        assertEquals(List.of(word), said.stream().map(Said::word).toList());
        assertEquals(POLISH_MISSPELLING, said.getFirst().message());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "The najemcas sign the lease before moving in.|najemcas",
            "Each kontenered process runs on the node.|kontenered",
            "The tenant will recieve the lease by mail.|recieve",
            "The German term is longer than Kindergeld in the form.|Kindergeld",
            "The nm value is shown below the chart.|nm",
            "The door carries the sign OSTRZEŻENIE for guests.|OSTRZEŻENIE"
        }
    )
    void keepsTheMisspellingForAWordNeitherDictionaryAcceptsInEnglishText(String body, String word) {
        List<Said> said = this.said(Language.ENGLISH, body);
        assertEquals(List.of(word), said.stream().map(Said::word).toList());
        assertEquals(ENGLISH_MISSPELLING, said.getFirst().message());
    }

    private List<Said> said(Language language, String body) {
        return new SpellingFindings(this.root, language).raised(body).stream().map(Said::of).toList();
    }

    private record Said(String word, String message, Optional<String> replacement) {

        static Said of(SpelledWord spelled) {
            Finding finding = spelled.finding();
            return new Said(spelled.word(), finding.message(), finding.replacement());
        }
    }
}
