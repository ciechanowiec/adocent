package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LanguageToolCategoriesTest {

    private static final int NAMED = 11;

    @Test
    void namesTheElevenCategoriesTheSpecificationStates() {
        assertEquals(NAMED, new LanguageToolCategories().names().size());
    }

    @Test
    void holdsACategoryTheSpecificationNames() {
        assertTrue(new LanguageToolCategories().holds("TYPOS"));
    }

    @Test
    void holdsNoCategoryTheSpecificationLeavesOut() {
        assertFalse(new LanguageToolCategories().holds("CREATIVE_WRITING"));
    }
}
