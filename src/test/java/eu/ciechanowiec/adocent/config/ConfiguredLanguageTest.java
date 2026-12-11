package eu.ciechanowiec.adocent.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.YamlText;
import eu.ciechanowiec.adocent.host.resource.SettingDefinition;
import org.junit.jupiter.api.Test;

/*
 * The language a document is read as when its filename chooses none. The key is optional, so what a
 * file that omits it leaves standing is asked about beside what a file that names one selects.
 */
class ConfiguredLanguageTest {

    @Test
    void readsTheLanguageTheConfigurationFileNames() {
        assertEquals(Language.POLISH, configured("defaultLanguage: pl\n"));
    }

    @Test
    void leavesTheBuiltInLanguageStandingWhenTheFileNamesNone() {
        assertEquals(Language.ENGLISH, configured("rules: {}\n"));
    }

    @Test
    void leavesTheBuiltInLanguageStandingWhenTheFileNamesNoLanguageOfThisRelease() {
        assertEquals(Language.ENGLISH, configured("defaultLanguage: de\n"));
    }

    @Test
    void takesTheBuiltInLanguageFromTheConfigurationSchema() {
        assertEquals(
            new SettingDefinition("defaultLanguage").defaultValue().asString(), configured("rules: {}\n").label()
        );
    }

    private static Language configured(String text) {
        return new ConfiguredLanguage(new YamlText(text).parsed()).fallback();
    }
}
