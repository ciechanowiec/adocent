package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.LanguageText;
import eu.ciechanowiec.adocent.rule.prose.fluff.Cliches;
import eu.ciechanowiec.adocent.rule.prose.fluff.TooWordy;
import eu.ciechanowiec.adocent.rule.prose.precision.Archaisms;
import eu.ciechanowiec.adocent.rule.prose.precision.Formal;
import eu.ciechanowiec.adocent.rule.prose.precision.Jargon;
import eu.ciechanowiec.adocent.rule.prose.precision.Needless;
import eu.ciechanowiec.adocent.rule.prose.precision.Nonwords;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How the wordiness, officialese, jargon, cliche and archaism lists read a Polish document.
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
            Arguments.of(new TooWordy(), "Wyżej wzmiankowanych zmian nie wdrożono."),
            Arguments.of(new TooWordy(), "Rezultat końcowy zależy od danych."),
            Arguments.of(new TooWordy(), "Zespół Fundacji ogłosił rezultat końcowy konkursu."),
            Arguments.of(new TooWordy(), "Wniosek rozpatruje Rada. Rezultat Końcowy Sp. z o.o. czeka na decyzję."),
            Arguments.of(new TooWordy(), "W chwili obecnej Docker obsługuje kompilację."),
            Arguments.of(new TooWordy(), "W chwili, gdy zapis się kończy, zamknij okno."),
            Arguments.of(new TooWordy(), "Ze względu na fakt, że plik jest pusty, zapis się nie udał."),
            Arguments.of(new TooWordy(), "Odpowiedź wyślemy w późniejszym terminie."),
            Arguments.of(new Needless(), "Proces cofa się do tyłu o jeden krok."),
            Arguments.of(new Needless(), "Wdrożenie nastąpi w miesiącu wrześniu."),
            Arguments.of(new Needless(), "Dostęp mają tylko i wyłącznie administratorzy."),
            Arguments.of(new Needless(), "Okres czasu wypowiedzenia wynosi trzy miesiące."),
            Arguments.of(new Needless(), "Technik musi podnieść do góry pokrywę licznika."),
            Arguments.of(new Needless(), "Poziom wody spadł w dół."),
            Arguments.of(new Needless(), "Pomiary warto ponownie powtórzyć."),
            Arguments.of(new Needless(), "Odczyty porównano w miesiącu lipcu."),
            Arguments.of(new Needless(), "Świadczenie, takie jak np. emerytura, wlicza się do dochodu."),
            Arguments.of(new Needless(), "Gmina prowadzi działania, jak np. szkolenia i ćwiczenia."),
            Arguments.of(new Formal(), "Uprzejmie informujemy o przerwie w dostawie."),
            Arguments.of(new Formal(), "Tegoż dnia poziom wody wzrósł."),
            Arguments.of(new Jargon(), "Ogarniemy temat po przerwie."),
            Arguments.of(new Jargon(), "Zadanie jest na tapecie od tygodnia."),
            Arguments.of(new Jargon(), "Zespół koncentruje się na tworzeniu wartości dla klientów."),
            Arguments.of(new Jargon(), "Liczy się doskonałość operacyjna."),
            Arguments.of(new Jargon(), "Nowa funkcja to quick win zespołu."),
            Arguments.of(new Cliches(), "Nowa wersja to strzał w dziesiątkę."),
            Arguments.of(new Cliches(), "Nowa funkcja to wisienka na torcie."),
            Arguments.of(new Cliches(), "Dostarczamy kompleksowe rozwiązania dla firm."),
            Arguments.of(new Cliches(), "Innowacyjność to fundament naszego sukcesu."),
            Arguments.of(new Cliches(), "Firma chce zmienić świat na lepsze."),
            Arguments.of(new Cliches(), "Zespół musi wyjść poza schemat."),
            Arguments.of(new Archaisms(), "Plik jest pusty, albowiem zapis się nie powiódł.")
        );
    }

    static Stream<Arguments> accepted() {
        return Stream.of(
            Arguments.of(new TooWordy(), "Dziś system działa szybciej, gdy pamięć jest wolna."),
            Arguments.of(new TooWordy(), "Raport wzmiankuje ten incydent."),
            Arguments.of(new TooWordy(), "W niektórych przypadkach pacjenci czują się gorzej po pierwszej dawce."),
            Arguments.of(new TooWordy(), "W większości przypadków poprawka działa od razu."),
            Arguments.of(new TooWordy(), "Możesz stracić część lub całość zainwestowanych pieniędzy."),
            Arguments.of(new TooWordy(), "Najemca ma miejsce zamieszkania w mieście."),
            Arguments.of(new TooWordy(), "Fundacja Rezultat Końcowy pokrywa resztę opłaty."),
            Arguments.of(new TooWordy(), "Wnioski przyjmuje Fundacja Rezultat Końcowy."),
            Arguments.of(new TooWordy(), "Wnioski przyjmuje Rezultat Końcowy Sp. z o.o."),
            Arguments.of(new TooWordy(), "Rezygnacja jest tak samo łatwa jak zapis."),
            Arguments.of(new TooWordy(), "Nagłówek pozwala zapisać pliki cookie, jak również je odczytać."),
            Arguments.of(new TooWordy(), "Formularz jest krótki, tak aby zmieścił się na jednej stronie."),
            Arguments.of(new TooWordy(), "Komunikat informuje użytkowników co do przyczyny."),
            Arguments.of(new Needless(), "Faktura autentyczna trafia do archiwum w okresie próbnym."),
            Arguments.of(new Needless(), "Współpracownicy razem ustalili termin."),
            Arguments.of(new Needless(), "Okres wypowiedzenia wynosi trzy miesiące."),
            Arguments.of(new Needless(), "Wynajmujący może podnieść czynsz raz w roku."),
            Arguments.of(new Needless(), "Najwyższy opad spadł 14 lipca."),
            Arguments.of(new Needless(), "Pomiary warto powtórzyć w przyszłym roku."),
            Arguments.of(new Needless(), "Pracownik porównywał odczyty dwa razy w miesiącu."),
            Arguments.of(new Needless(), "Najemca zgłasza awarię instalacji wodnej."),
            Arguments.of(new Needless(), "Alerty przychodzą na telefon komórkowy."),
            Arguments.of(new Needless(), "Ładowarka do komórki leży w torbie."),
            Arguments.of(new Needless(), "Świadczenie, takie jak emerytura, wlicza się do dochodu."),
            Arguments.of(new Needless(), "Gmina prowadzi działania, np. szkolenia i ćwiczenia."),
            Arguments.of(new Needless(), "Zrób to tak, jak zalecają lekarze, np. codziennie."),
            Arguments.of(new Formal(), "Ta umowa obowiązuje od podpisania."),
            Arguments.of(new Formal(), "Niniejsza umowa obowiązuje od podpisania."),
            Arguments.of(new Formal(), "Tego dnia poziom wody wzrósł."),
            Arguments.of(new Jargon(), "Temat ogarnia cały zespół, a adres serwera jest stały."),
            Arguments.of(new Jargon(), "System operacyjny zajmuje część pamięci operacyjnej."),
            Arguments.of(new Jargon(), "Wynajmujący usuwa awarię, chyba że powstała z winy najemcy."),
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
            Arguments.of(new Cliches(), "Najemca nie może zmienić sposobu używania lokalu."),
            Arguments.of(new Cliches(), "Pomiary sprawdzą, czy opad był wyjątkowy."),
            Arguments.of(new Archaisms(), "Plik jest pusty, bowiem zapis się nie powiódł."),
            Arguments.of(new Archaisms(), "Odpływ zwalnia, bo w korycie zalegają gałęzie.")
        );
    }

    static Stream<String> repeatingInEveryForm() {
        return Stream.of(
            "Wózek cofnął się do tyłu o metr.",
            "Cofnij się do tyłu o krok.",
            "Pojazd cofający się do tyłu włącza sygnał.",
            "Kurier wrócił z powrotem do magazynu.",
            "Wróć z powrotem do menu.",
            "Pracownicy wracający z powrotem z urlopu zgłaszają się do działu.",
            "Zespół kontynuował dalej testy.",
            "Kontynuuj dalej instalację.",
            "Prace kontynuowane dalej przez zespół trwają rok.",
            "Zespół nadal kontynuował testy.",
            "Nadal kontynuuj instalację.",
            "Prace nadal kontynuowane przez zespół trwają rok.",
            "Technik ponownie powtórzył pomiar.",
            "Ponownie powtórz pomiar.",
            "Ponownie powtórzony pomiar dał ten sam wynik.",
            "Zespoły współpracowały razem przez rok.",
            "Współpracujcie razem nad raportem.",
            "Działy współpracujące razem dzielą budżet.",
            "Uważaj, aby nie spaść w dół.",
            "Nie spadnij w dół ze schodów.",
            "Kamienie spadające w dół blokują drogę.",
            "Operator podniósł do góry ramię dźwigu.",
            "Podnieś do góry pokrywę.",
            "Pokrywa podniesiona do góry odsłania złącze.",
            "Operator podnosi do góry ramię dźwigu.",
            "Wiatr uniósł do góry liście.",
            "Unieś do góry ramię.",
            "Liczba cząstek unoszonych do góry rośnie.",
            "Ciepłe powietrze unosi się do góry."
        );
    }

    static Stream<String> sharingAWordWithARepetition() {
        return Stream.of(
            "Wózek cofnął się o metr.",
            "Kurier wrócił do magazynu.",
            "Wróć do menu.",
            "Kontynuuj, dalej opisano kolejne kroki.",
            "Technik powtórzył pomiar.",
            "Zespoły współpracowały przez rok.",
            "Kamienie spadające z hałdy blokują drogę.",
            "Operator podniósł ramię dźwigu.",
            "Podnieś pokrywę.",
            "Podnieś skrzynię do górnej półki.",
            "Limit można podnieść do 64 GB.",
            "Wiatr uniósł liście.",
            "Liczba cząstek unoszonych przez prąd rośnie.",
            "Unieś ramię do górnej pozycji."
        );
    }

    @ParameterizedTest
    @MethodSource("repeatingInEveryForm")
    void objectsToAPhraseThatSaysOneThingTwiceInEveryFormOfItsVerb(String text) {
        assertEquals(1, this.polish(new Needless(), text).size(), text);
    }

    @ParameterizedTest
    @MethodSource("sharingAWordWithARepetition")
    void leavesAloneTheVerbWithoutTheWordThatRepeatsIt(String text) {
        assertEquals(List.of(), this.polish(new Needless(), text), text);
    }

    @ParameterizedTest
    @MethodSource("rejected")
    void objectsToTheWordingOfItsCorpus(BuiltInCheck check, String text) {
        assertEquals(1, this.polish(check, text).size(), text);
    }

    @ParameterizedTest
    @MethodSource("accepted")
    void leavesOrdinaryPolishAlone(BuiltInCheck check, String text) {
        assertEquals(List.of(), this.polish(check, text), text);
    }

    @ParameterizedTest
    @ValueSource(strings = {"tak naprawdę", "w każdym bądź razie", "jak wiadomo", "wziąść", "napewno", "włanczać"})
    void leavesThePhrasesOfThePolishGroupToThatGroup(String phrase) {
        String text = "Zapis " + phrase + " trwa.";
        Stream.of(new TooWordy(), new Cliches(), new Nonwords(), new Needless(), new Formal())
            .forEach(check -> assertEquals(List.of(), this.polish(check, text), phrase));
    }

    private List<Finding> polish(BuiltInCheck check, String text) {
        return new LanguageText(this.root, Language.POLISH).checked(check, text);
    }
}
