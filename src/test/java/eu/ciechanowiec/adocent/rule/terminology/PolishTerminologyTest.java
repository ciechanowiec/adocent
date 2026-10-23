package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.rule.PolishText;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How the abbreviation and word-list rules read a Polish document.
 *
 * <p>A Polish document is read with Polish clippings and with the spellings of names that no
 * language changes. The English entries that prescribe an English word, such as the one for
 * {@code e-mail}, stay out of a Polish document, and so do the English entries for software verbs:
 * the Polish verbs of the same scenarios, in software and in everyday prose, are left alone.
 */
class PolishTerminologyTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(strings = {"Pobierz repo z serwera.", "Otwórz apkę na telefonie.", "Zmień konfig przed startem."})
    void objectsToAClippedWord(String text) {
        assertEquals(
            1, new PolishText(this.root).checked(new Abbreviations(new Vocabulary(Set.of())), text).size(), text
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Pobierz repozytorium z serwera.", "Poziom głośności wynosi 40 dB.", "Plik APK jest gotowy.",
            "Otwórz plik konfiguracyjny w edytorze tekstu."
        }
    )
    void acceptsTheFullWord(String text) {
        assertEquals(
            List.of(), new PolishText(this.root).checked(new Abbreviations(new Vocabulary(Set.of())), text), text
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Podejdź do info kiosku.", "Dwa info kioski stoją w holu.", "Godziny otwarcia sprawdzisz w info kiosku."
        }
    )
    void acceptsAClippingInsideADeclaredTerm(String text) {
        Abbreviations rule = new Abbreviations(new Vocabulary(Set.of("info kiosk")));
        assertEquals(List.of(), new PolishText(this.root).checked(rule, text), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Podaj info przy kasie.", "To info jest nieaktualne.", "Info kiosk stoi przy wejściu.",
            "Podejdź do info-kiosku."
        }
    )
    void objectsToAClippingOutsideADeclaredTerm(String text) {
        Abbreviations rule = new Abbreviations(new Vocabulary(Set.of("info kiosk")));
        assertEquals(1, new PolishText(this.root).checked(rule, text).size(), text);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Sieć WiFi jest dostępna.", "Klaster działa na k8s."})
    void objectsToANameSpelledAnotherWay(String text) {
        WordList rule = new WordList(new Vocabulary(Set.of()));
        assertEquals(1, new PolishText(this.root).checked(rule, text).size(), text);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Wyślij e-mail do zespołu.", "Kliknij przycisk OK."})
    void leavesPolishSpellingAlone(String text) {
        WordList rule = new WordList(new Vocabulary(Set.of()));
        assertEquals(List.of(), new PolishText(this.root).checked(rule, text), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Woda nie zabija zarazków, jeśli nie jest gorąca.", "Mydło i woda zabijają zarazki na dłoniach.",
            "Sąd może rozwiązać umowę.", "Kosz ma bezdotykową pokrywę.", "Nie dotykaj twarzy.",
            "Dane osobowe są przetwarzane zgodnie z prawem.", "Alerty przychodzą na telefon komórkowy.",
            "Aby zatrzymać serwer, zakończ proces.", "Dotknij ekranu, aby kontynuować.",
            "Polecenie kill the process zatrzymuje serwer.", "Napis touch the screen pojawia się na ekranie."
        }
    )
    void leavesTheVerbsOfTheEnglishSoftwareEntriesAlone(String text) {
        WordList rule = new WordList(new Vocabulary(Set.of()));
        assertEquals(List.of(), new PolishText(this.root).checked(rule, text), text);
    }
}
