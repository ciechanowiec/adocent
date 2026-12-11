package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import eu.ciechanowiec.adocent.rule.prose.mechanics.ColonCase;
import eu.ciechanowiec.adocent.rule.prose.mechanics.Repetition;
import eu.ciechanowiec.adocent.rule.prose.voice.Exclamation;
import eu.ciechanowiec.adocent.rule.prose.voice.Hyperbole;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How the punctuation and repetition rules read a Polish document.
 *
 * <p>Each rule reads a word in any alphabet, so a Polish word that ends in a letter with a diacritic
 * is read whole, as an English word is.
 */
class PolishMechanicsTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(strings = {"Pula opróżnia się w sekundę!", "Zamknij drzwi!", "To działa od razu!"})
    void objectsToAnExclamationPoint(String text) {
        assertEquals(1, new LanguageText(this.root, Language.POLISH).checked(new Exclamation(), text).size(), text);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Pula opróżnia się w sekundę!!", "Czy to naprawdę działa?!", "Już?!?"})
    void objectsToRepeatedTerminalPunctuation(String text) {
        assertEquals(1, new LanguageText(this.root, Language.POLISH).checked(new Hyperbole(), text).size(), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Brama jest jest otwarta.", "Zmianę zapisano w w rejestrze.", "Wpis dotyczy każdej każdej pozycji."
        }
    )
    void objectsToAWordRepeatedImmediately(String text) {
        assertEquals(1, new LanguageText(this.root, Language.POLISH).checked(new Repetition(), text).size(), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Cena dostawy nie zależy od ceny towaru.", "Każda zmiana, każda poprawka trafia do rejestru.",
            "Obecny przepust przepuścił cały przepływ."
        }
    )
    void acceptsDistinctWords(String text) {
        assertEquals(0, new LanguageText(this.root, Language.POLISH).checked(new Repetition(), text).size(), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Wynik jest jeden: Źródło danych nie odpowiada.",
            "Zasada jest prosta: Łączymy tylko zapisane pliki."}
    )
    void objectsToACapitalWithADiacriticAfterAColon(String text) {
        assertEquals(
            1, new LanguageText(this.root, Language.POLISH).checked(new ColonCase(new Vocabulary(Set.of())), text)
                .size(), text
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"Wynik jest jeden: źródło danych nie odpowiada.", "Pole ma nazwę: ŁĄCZNIK_GŁÓWNY."})
    void acceptsLowercaseOrShoutedWordsAfterAColon(String text) {
        assertEquals(
            0, new LanguageText(this.root, Language.POLISH).checked(new ColonCase(new Vocabulary(Set.of())), text)
                .size(), text
        );
    }
}
