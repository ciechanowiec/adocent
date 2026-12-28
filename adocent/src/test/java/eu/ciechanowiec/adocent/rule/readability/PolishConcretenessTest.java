package eu.ciechanowiec.adocent.rule.readability;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.YamlText;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How the concreteness rule reads a Polish sentence against the Polish cap.
 *
 * <p>Sentences built from abstract values and management vocabulary are reported. Contract clauses, reports and
 * instructions, whose
 * legal or ordinary words the Polish norms rate in the middle of the scale, are not. A participle or
 * an inflected noun is graded by the dictionary form it is written from.
 */
class PolishConcretenessTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Kierujemy się wartościami, takimi jak uczciwość, godność, odpowiedzialność, zaangażowanie i pasja.",
            "Autor analizuje sens cierpienia w kontekście nadziei i odpowiedzialności moralnej.",
            "Nowa marka odzwierciedla naszą tożsamość, ambicje i zaangażowanie w zrównoważony rozwój.",
            "Strategicznym priorytetem jest ciągła optymalizacja procesów i maksymalizacja wartości dla interesariuszy."
        }
    )
    void objectsToASentenceBuiltFromAbstractWords(String sentence) {
        assertEquals(1, new LanguageText(this.root, Language.POLISH).checked(rule(), sentence).size(), sentence);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Wykonawca ponosi odpowiedzialność za szkody wyrządzone przez podwykonawców jak za własne działania.",
            "Naruszenie obowiązku zachowania tajemnicy uprawnia drugą stronę do rozwiązania umowy bez wypowiedzenia.",
            "Poufność informacji obowiązuje strony także po wygaśnięciu umowy, bez ograniczenia w czasie.",
            "Analiza wyników wskazuje na związek między poziomem wykształcenia a zadowoleniem z pracy.",
            "Serwer zapisuje każde zapytanie w dzienniku, który leży w katalogu domowym użytkownika.",
            "Najemca dokonuje drobnych napraw lokalu na własny koszt i przedkłada wynajmującemu rachunki."
        }
    )
    void acceptsLegalReportAndInstructionSentences(String sentence) {
        assertEquals(List.of(), new LanguageText(this.root, Language.POLISH).checked(rule(), sentence), sentence);
    }

    /*
     * The sentences differ in one abstract word, which brings the second one to seven graded words.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Nasze wartości to uczciwość, godność, odpowiedzialność, zaangażowanie i pasja.|0",
            "Nasze wartości to uczciwość, godność, odpowiedzialność, zaangażowanie, szacunek i pasja.|1"
        }
    )
    void judgesOnlyASentenceWithSevenGradedWords(String sentence, int expected) {
        assertEquals(expected, new LanguageText(this.root, Language.POLISH).checked(rule(), sentence).size(), sentence);
    }

    @ParameterizedTest
    @CsvSource(
        {
            "wzmiankowanej, wzmiankować",
            "zastosowania, zastosowanie",
            "kroki, krok",
            "koszty, koszt",
            "celu, cel"
        }
    )
    void gradesAnInflectedFormByItsDictionaryForm(String inflected, String lemma) {
        assertEquals(
            new PolishAbstractness(lemma).grade().orElseThrow(),
            new PolishAbstractness(inflected).grade().orElseThrow(),
            inflected
        );
    }

    private static ConcreteVocabulary rule() {
        return new ConcreteVocabulary(
            new EffectiveConfiguration(new YamlText("{}").parsed(), new RuleCatalog(), Language.POLISH)
        );
    }
}
