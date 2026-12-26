package eu.ciechanowiec.adocent.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.YamlText;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import org.junit.jupiter.api.Test;

class PolishDefaultsTest {

    @Test
    void usesTheSharedEnglishAboutTextWithoutAProjectOverride() {
        String about = configuration("{}").fragment("about").orElseThrow();
        assertTrue(about.startsWith("== About the Document"));
        assertTrue(about.contains("link:README-guideline-writing.adoc["));
        assertEquals(new BuiltInDefaults().fragment("about").orElseThrow(), about);
    }

    @Test
    void keepsSharedProjectFragmentsAheadOfBuiltInEnglishText() {
        assertEquals(
            "== Project Notes", configuration("document:\n  about: '== Project Notes'\n").fragment("about")
                .orElseThrow()
        );
    }

    @Test
    void keepsLanguageSpecificProjectFragmentsAheadOfSharedText() {
        String yaml = "document:\n  about: '== Shared'\nlanguages:\n  pl:\n    document:\n      about: '== Lokalne'\n";
        assertEquals("== Lokalne", configuration(yaml).fragment("about").orElseThrow());
    }

    private static EffectiveConfiguration configuration(String yaml) {
        return new EffectiveConfiguration(new YamlText(yaml).parsed(), new RuleCatalog(), Language.POLISH);
    }
}
