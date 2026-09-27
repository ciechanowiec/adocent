package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.PolishText;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How the word-list rules read a Polish document.
 *
 * <p>Each rule reads the corpus of the document language, and each corpus entry covers the inflected
 * forms of its wording. The accepted sentences carry ordinary Polish that shares a stem or a word
 * with an entry, which the corpus has to leave alone.
 */
class PolishWordListTest {

    @TempDir
    private Path root;

    static Stream<Arguments> rejected() {
        return Stream.of(
            Arguments.of(new TooWordy(), "W dniu dzisiejszym system działa szybciej."),
            Arguments.of(new TooWordy(), "Z uwagi na fakt, że plik jest duży, zapis trwa długo."),
            Arguments.of(new Needless(), "Proces cofa się do tyłu o jeden krok."),
            Arguments.of(new Needless(), "Wdrożenie nastąpi w miesiącu wrześniu."),
            Arguments.of(new Needless(), "Dostęp mają tylko i wyłącznie administratorzy."),
            Arguments.of(new Formal(), "Niniejsza umowa obowiązuje od podpisania."),
            Arguments.of(new Formal(), "Uprzejmie informujemy o przerwie w dostawie."),
            Arguments.of(new Jargon(), "Ogarniemy temat po przerwie."),
            Arguments.of(new Jargon(), "Zadanie jest na tapecie od tygodnia."),
            Arguments.of(new Jargon(), "Zespół koncentruje się na tworzeniu wartości dla klientów."),
            Arguments.of(new Jargon(), "Liczy się doskonałość operacyjna."),
            Arguments.of(new Cliches(), "Nowa wersja to strzał w dziesiątkę."),
            Arguments.of(new Cliches(), "Nowa funkcja to wisienka na torcie."),
            Arguments.of(new Cliches(), "Dostarczamy kompleksowe rozwiązania dla firm."),
            Arguments.of(new Cliches(), "Innowacyjność to fundament naszego sukcesu."),
            Arguments.of(new Archaisms(), "Plik jest pusty, albowiem zapis się nie powiódł."),
            Arguments.of(new Slang(), "Nwm, czy zapis się powiódł."),
            Arguments.of(new Cursing(), "Ten kurwa plik znowu zniknął."),
            Arguments.of(new OffensiveTerms(), "Zespół nazwał go czarnuchem."),
            Arguments.of(new Nonwords(), "Wczoraj poszłem do biura."),
            Arguments.of(new Nonwords(), "Opis jest przekonywujący."),
            Arguments.of(new Uncomparables(), "To bardzo optymalne ustawienie."),
            Arguments.of(new Uncomparables(), "To najoptymalniejsze ustawienie."),
            Arguments.of(new Uncomparables(), "Kod działa bardziej idealnie niż wcześniej."),
            Arguments.of(new Apologizing(), "Potrzebne są dalsze badania.")
        );
    }

    static Stream<Arguments> accepted() {
        return Stream.of(
            Arguments.of(new TooWordy(), "Dziś system działa szybciej, gdy pamięć jest wolna."),
            Arguments.of(new Needless(), "Faktura autentyczna trafia do archiwum w okresie próbnym."),
            Arguments.of(new Needless(), "Współpracownicy razem ustalili termin."),
            Arguments.of(new Formal(), "Ta umowa obowiązuje od podpisania."),
            Arguments.of(new Jargon(), "Temat ogarnia cały zespół, a adres serwera jest stały."),
            Arguments.of(new Cliches(), "Lista jest posortowana od A do Z."),
            Arguments.of(new Cliches(), "Gmina sadzi drzewa zgodnie z zasadą zrównoważonego rozwoju."),
            Arguments.of(new Jargon(), "Wartość dodana brutto wzrosła o 2 procent."),
            Arguments.of(new Jargon(), "Synergia leków wzmacnia ich działanie."),
            Arguments.of(new Jargon(), "Kwota zawiera podatek od wartości dodanej w wysokości 23 procent."),
            Arguments.of(new Jargon(), "Funkcja umożliwia tworzenie wartości domyślnych dla każdego pola."),
            Arguments.of(new Jargon(), "Skonfiguruj port forwarding na routerze."),
            Arguments.of(new Jargon(), "Ankieta objęła klientów w centrum handlowym."),
            Arguments.of(new Jargon(), "Sąsiedzi procesowali się o granicę działki."),
            Arguments.of(new Cliches(), "Na pierwszy rzut oka wynik jest poprawny."),
            Arguments.of(new Archaisms(), "Plik jest pusty, bowiem zapis się nie powiódł."),
            Arguments.of(new Slang(), "Nie wiem, czy zapis się powiódł."),
            Arguments.of(new Cursing(), "Protokół obsługuje dupleks i szyfr cipher."),
            Arguments.of(new OffensiveTerms(), "Ciotka odwiedziła Szwabię."),
            Arguments.of(new Nonwords(), "Wczoraj poszłam do biura, a on wyszedł."),
            Arguments.of(new Uncomparables(), "To bardzo dobre i jedyne ustawienie."),
            Arguments.of(new Uncomparables(), "Kod działa zupełnie inaczej niż wcześniej."),
            Arguments.of(new Apologizing(), "Badania trwały dwa lata.")
        );
    }

    @ParameterizedTest
    @MethodSource("rejected")
    void objectsToTheWordingOfItsCorpus(BuiltInCheck check, String text) {
        List<Finding> found = new PolishText(this.root).checked(check, text);
        assertEquals(1, found.size(), text);
    }

    @ParameterizedTest
    @MethodSource("accepted")
    void leavesOrdinaryPolishAlone(BuiltInCheck check, String text) {
        assertEquals(List.of(), new PolishText(this.root).checked(check, text), text);
    }

    @ParameterizedTest
    @ValueSource(strings = {"tak naprawdę", "w każdym bądź razie", "jak wiadomo", "wziąść", "napewno", "włanczać"})
    void leavesThePhrasesOfThePolishGroupToThatGroup(String phrase) {
        String text = "Zapis " + phrase + " trwa.";
        Stream.of(new TooWordy(), new Cliches(), new Nonwords(), new Needless(), new Formal())
            .forEach(check -> assertEquals(List.of(), new PolishText(this.root).checked(check, text), phrase));
    }
}
