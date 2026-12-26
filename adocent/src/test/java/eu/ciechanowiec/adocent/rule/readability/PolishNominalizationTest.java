package eu.ciechanowiec.adocent.rule.readability;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.YamlText;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * How the nominalization count reads a Polish sentence.
 *
 * <p>A word counts when the dictionary reads it only as a noun and as a verbal noun or an abstract
 * noun. Words that also read as verbs or adverbs, and nouns whose case ending merely resembles a
 * verbal noun, are left uncounted.
 */
class PolishNominalizationTest {

    @TempDir
    private Path root;

    @Test
    void objectsToASentenceStackingVerbalAndAbstractNouns() {
        String sentence = "Analizowanie wymagań, projektowanie rozwiązania, testowanie wersji, wdrażanie aktualizacji, "
            + "dokumentowanie konfiguracji i monitorowanie wydajności wymagają koordynacji.";
        assertEquals(1, new LanguageText(this.root, Language.POLISH).checked(rule(), sentence).size());
    }

    @Test
    void leavesVerbsAdverbsAndOrdinaryNounsUncounted() {
        String sentence = "Plik zostanie zdecydowanie szybciej zapisany na ekranie, w domenie, na tokenie, "
            + "w Poznaniu, w oceanie, na kolanie i w Szwecji, gdy zostanie zamknięty.";
        assertEquals(List.of(), new LanguageText(this.root, Language.POLISH).checked(rule(), sentence));
    }

    @Test
    void leavesOrdinaryNounsWithTheEndingsOfVerbalNounsUncounted() {
        String sentence = "Administrator z uprawnieniami pobiera z serwera wydań listę zadań, a najemca oddaje lokal "
            + "z dwóch pomieszczeń w stanie niepogorszonym i płaci za wywóz odpadów według wskazań liczników, "
            + "zależnie od poziomu wody.";
        assertEquals(List.of(), new LanguageText(this.root, Language.POLISH).checked(rule(), sentence));
    }

    private static NominalizationDensity rule() {
        return new NominalizationDensity(
            new EffectiveConfiguration(new YamlText("{}").parsed(), new RuleCatalog(), Language.POLISH)
        );
    }
}
