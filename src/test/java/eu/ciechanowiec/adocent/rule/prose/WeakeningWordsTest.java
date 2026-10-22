package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.rule.EnglishText;
import eu.ciechanowiec.adocent.rule.PolishText;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How the weakening-word check reads a degree word and an emphasizing word.
 *
 * <p>Each language carries the same scenarios: a degree word before an adjective, before an adverb,
 * before an italic adjective and in bold, a degree word opening a sentence, and an emphasizing word
 * before a verb and at the start of a sentence. Accepted sentences hold a degree word before a noun or
 * an article, inside a quotation, inside code, as part of a name, before a monospaced span, a degree
 * word the absolute adjective check reports, and a longer word that only contains a listed one. The
 * English the very first and not quite, and the Polish dość before a gerund and tak naprawdę, are the
 * native cases of each language.
 */
class WeakeningWordsTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Ultraviolet light is very harmful to living cells.|very",
            "The disk fills quite quickly during a backup.|quite",
            "The fix is very simple to apply.|very",
            "The update is quite large for a phone.|quite",
            "The setting is very _important_ for the backup.|very",
            "The cable is *very* short for the room.|very",
            "Very small files load at once.|Very",
            "You really don't want the cookie to leak.|really",
            "The server actually restarts twice a day.|actually",
            "Actually, the server restarts twice a day.|Actually"
        }
    )
    void reportsTheEnglishWord(String sentence, String word) {
        List<Finding> found = new EnglishText(this.root).checked(new WeakeningWords(), sentence);
        assertEquals(1, found.size(), sentence);
        assertSpan(found.getFirst(), sentence, word);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Promieniowanie jest bardzo szkodliwe dla komórek.|bardzo",
            "Wulkan powstaje dosyć szybko jak na procesy geologiczne.|dosyć",
            "Poprawka jest niezwykle prosta we wdrożeniu.|niezwykle",
            "Aktualizacja jest dość duża dla telefonu.|dość",
            "Ustawienie jest bardzo _ważne_ dla kopii zapasowej.|bardzo",
            "Kabel jest *bardzo* krótki dla tego pokoju.|bardzo",
            "Bardzo małe pliki ładują się od razu.|Bardzo",
            "Plik cookie naprawdę nie powinien wyciec.|naprawdę",
            "Serwer naprawdę uruchamia się dwa razy dziennie.|naprawdę",
            "Naprawdę, serwer uruchamia się dwa razy dziennie.|Naprawdę"
        }
    )
    void reportsThePolishWord(String sentence, String word) {
        List<Finding> found = new PolishText(this.root).checked(new WeakeningWords(), sentence);
        assertEquals(1, found.size(), sentence);
        assertSpan(found.getFirst(), sentence, word);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The log keeps quite a few entries.",
            "The guide says \"`the result is very good`\" in its summary.",
            "Set `very` to true in the file.",
            "Install Really Simple Security on the site.",
            "The value is very `high` now.",
            "The new setting is very unique.",
            "The actual value is five, and the quiet room is ready.",
            "The very first run creates the file.",
            "The result is not quite right yet."
        }
    )
    void leavesOtherEnglishWordingAlone(String sentence) {
        assertEquals(List.of(), new EnglishText(this.root).checked(new WeakeningWords(), sentence), sentence);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Etykieta daje dość kontekstu, by rozpoznać źródło.",
            "Poradnik mówi \"`wynik jest bardzo dobry`\" w podsumowaniu.",
            "Ustaw `bardzo` na true w pliku.",
            "Zainstaluj wtyczkę Bardzo Prosty Formularz na stronie.",
            "Wartość jest bardzo `wysoka` teraz.",
            "To bardzo optymalne ustawienie.",
            "Prawdziwa wartość wynosi pięć, a nienaprawdę nie jest słowem.",
            "Użytkownicy mają dość czekania na odpowiedź.",
            "Tak naprawdę ten parametr nie ma znaczenia."
        }
    )
    void leavesOtherPolishWordingAlone(String sentence) {
        assertEquals(List.of(), new PolishText(this.root).checked(new WeakeningWords(), sentence), sentence);
    }

    private static void assertSpan(Finding finding, String sentence, String word) {
        assertEquals(sentence.indexOf(word) + 1, finding.span().startColumn(), sentence);
        assertEquals(sentence.indexOf(word) + word.length(), finding.span().endColumn(), sentence);
    }
}
