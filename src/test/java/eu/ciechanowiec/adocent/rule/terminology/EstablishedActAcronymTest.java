package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * An established act name in Polish text follows the act abbreviation rule rather than the letters of
 * its title, while the same capitals elsewhere remain an acronym.
 */
class EstablishedActAcronymTest {

    private static final Acronyms RULE = new Acronyms(new Vocabulary(Set.of()));

    @Test
    void leavesTheRegulationsNameInPolishTextToTheAbbreviationRule(@TempDir Path root) {
        assertEquals(
            List.of(), new LanguageText(root, Language.POLISH).checked(
                RULE, "Rozporządzenie (UE) 2016/679 w sprawie ochrony danych (RODO) chroni dane. Spółka stosuje RODO."
            )
        );
    }

    @Test
    void keepsTheSameCapitalsAnAcronymInEnglishText(@TempDir Path root) {
        assertEquals(
            List.of("'RODO' is used before the document expands it; write its full name followed by '(RODO)'"),
            new LanguageText(root, Language.ENGLISH).checked(RULE, "The company applies RODO.").stream()
                .map(Finding::message).toList()
        );
    }

    @Test
    void stillChecksAnotherAcronymInPolishText(@TempDir Path root) {
        assertEquals(
            List.of("'UODO' is used before the document expands it; write its full name followed by '(UODO)'"),
            new LanguageText(root, Language.POLISH).checked(RULE, "Spółka zawiadamia UODO.").stream()
                .map(Finding::message).toList()
        );
    }
}
