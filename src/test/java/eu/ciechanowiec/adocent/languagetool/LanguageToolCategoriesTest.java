package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.languagetool.rules.Rule;

class LanguageToolCategoriesTest {

    private static final int NAMED = 30;

    @Test
    void namesTheCategoriesTheSpecificationStates() {
        assertEquals(NAMED, new LanguageToolCategories().names().size());
    }

    @Test
    void holdsACategoryTheSpecificationNames() {
        assertTrue(new LanguageToolCategories().holds("TYPOS"));
    }

    @Test
    void holdsNoCategoryLanguageToolNeverDeclares() {
        assertFalse(new LanguageToolCategories().holds("NO_SUCH_CATEGORY"));
    }

    /*
     * The set is stated here, in the configuration schema and in the specification, and it has to be
     * the set the embedded release actually files rules under. A release that added a category would
     * otherwise hide every rule of it, which is a loss no diagnostic would report.
     */
    @Test
    void namesEveryCategoryTheEmbeddedReleaseDeclares() {
        assertEquals(declared(), new LanguageToolCategories().names());
    }

    private static Set<String> declared() {
        return Arrays.stream(Language.values())
            .flatMap(language -> new LanguageToolEngine().startedFor(language).getAllRules().stream())
            .map(Rule::getCategory)
            .map(category -> category.getId().toString())
            .collect(Collectors.toUnmodifiableSet());
    }
}
