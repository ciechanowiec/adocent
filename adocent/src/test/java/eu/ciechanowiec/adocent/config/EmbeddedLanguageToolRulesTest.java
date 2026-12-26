package eu.ciechanowiec.adocent.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import org.junit.jupiter.api.Test;

/*
 * The stand-in accepts what the configuration schema already accepted by form, because this build
 * carries no LanguageTool version to resolve an identifier against.
 */
class EmbeddedLanguageToolRulesTest {

    @Test
    void acceptsAnIdentifierTheSchemaAcceptedByForm() {
        assertTrue(new EmbeddedLanguageToolRules().declares("EN_A_VS_AN"));
    }

    @Test
    void acceptsNoEmptyIdentifier() {
        assertFalse(new EmbeddedLanguageToolRules().declares(""));
    }

    @Test
    void treatsEveryCategoryAsCoveringEveryLanguage() {
        assertTrue(new EmbeddedLanguageToolRules().covers("STYLE", Language.POLISH));
        assertTrue(new EmbeddedLanguageToolRules().covers("TYPOS", Language.ENGLISH));
    }
}
