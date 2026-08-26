package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Language;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LanguageToolRegistryTest {

    private static final String SHARED = "DASH_RULE";

    @Test
    void statesEveryRuleOfEitherLanguageOnce() {
        List<String> stated = entries().stream()
            .map(entry -> entry.rule().upstreamId())
            .toList();
        assertFalse(stated.isEmpty());
        assertEquals(stated.stream().distinct().count(), stated.size());
    }

    @Test
    void statesTheLanguagesOfARuleOnlyOneOfThemDeclares() {
        assertEquals(Set.of(Language.POLISH), found("MORFOLOGIK_RULE_PL_PL").languages());
    }

    /*
     * Both languages declare this identifier, and each describes it in its own words. The entry
     * takes the languages of both and the wording of the language declared first, so that the
     * effective registry reads the same in every run.
     */
    @Test
    void joinsTheLanguagesOfARuleBothOfThemDeclare() {
        LanguageToolEntry joined = found(SHARED);
        assertEquals(Set.of(Language.ENGLISH, Language.POLISH), joined.languages());
        assertEquals(
            new LanguageToolCatalog(Language.ENGLISH).rule(SHARED).orElseThrow(), joined.rule()
        );
    }

    @Test
    void statesNoRuleOfACategoryTheSpecificationLeavesOut() {
        assertTrue(entries().stream().noneMatch(entry -> entry.rule().upstreamId().startsWith("E_PRIME")));
    }

    private static LanguageToolEntry found(String upstreamId) {
        return entries().stream()
            .filter(entry -> entry.rule().upstreamId().equals(upstreamId))
            .findFirst()
            .orElseThrow();
    }

    private static List<LanguageToolEntry> entries() {
        return new LanguageToolRegistry().entries();
    }
}
