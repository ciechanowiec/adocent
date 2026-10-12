package eu.ciechanowiec.adocent.rule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.config.YamlText;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.EnumSource;

@ParameterizedClass
@EnumSource(Language.class)
class ConfiguredSettingTest {

    private static final String EMPTY = "{}";

    private final Language language;

    ConfiguredSettingTest(Language language) {
        this.language = language;
    }

    @Test
    void readsTheSettingTheCatalogDeclaresForTheRule() {
        assertEquals(
            8, new ConfiguredSetting(configuration(), RuleId.of("Structure", "HeadingLength")).value()
        );
    }

    @Test
    void refusesToReadASettingTheCatalogDeclaresForNoRule() {
        ConfiguredSetting asked = new ConfiguredSetting(
            configuration(), RuleId.of("Structure", "HeadingPunctuation")
        );
        assertEquals(
            "The rule catalog declares no numeric setting for Structure.HeadingPunctuation",
            assertThrows(FailedRunException.class, asked::value).getMessage()
        );
    }

    private EffectiveConfiguration configuration() {
        return new EffectiveConfiguration(
            new YamlText(EMPTY).parsed(), new RuleCatalog(), this.language
        );
    }
}
