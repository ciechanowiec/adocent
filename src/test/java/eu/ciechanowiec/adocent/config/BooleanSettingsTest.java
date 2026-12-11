package eu.ciechanowiec.adocent.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.YamlText;
import eu.ciechanowiec.adocent.host.resource.JarVersion;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

@ParameterizedClass
@EnumSource(Language.class)
class BooleanSettingsTest {

    private static final RuleId ACRONYMS = RuleId.of("Terminology", "Acronyms");

    private final Language language;

    BooleanSettingsTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(strings = {"true", "false"})
    void acceptsActualBooleanValues(String value) {
        assertDoesNotThrow(
            () -> new ConfigurationSchema().validated(
                new YamlText(
                    "version: " + new JarVersion().reported() + "\ndocument:\n  expandInEachSection: " + value
                ).parsed()
            )
        );
        assertEquals(
            Boolean.valueOf(value), this.of("document:\n  expandInEachSection: " + value).expandInEachSection()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "1", "1.0", "'false'", "'true'", "on", "off", "null", "[]", "{}"})
    void rejectsEveryNonBooleanPolicyValue(String value) {
        String written = "version: " + new JarVersion().reported() + "\ndocument:\n  expandInEachSection: " + value;
        assertThrows(
            FailedRunException.class, () -> new ConfigurationSchema().validated(new YamlText(written).parsed())
        );
    }

    @Test
    void expandsInEachSectionByDefault() {
        EffectiveConfiguration configuration = this.of("rules: {}");
        assertTrue(configuration.expandInEachSection());
        assertEquals(Optional.empty(), configuration.setting(ACRONYMS));
        assertEquals(Optional.empty(), configuration.setting(RuleId.of("Polish", "ActAbbreviation")));
    }

    @Test
    void takesTheLanguageValueBeforeTheTopLevelValue() {
        assertFalse(this.of("document:\n  expandInEachSection: false").expandInEachSection());
        assertTrue(
            this.of(
                "document:\n  expandInEachSection: false\nlanguages:\n  " + this.language.label()
                    + ":\n    document:\n      expandInEachSection: true"
            ).expandInEachSection()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "rules:\n  Terminology.Acronyms:\n    expandInEachSection: false|rules.Terminology.Acronyms",
            "rules:\n  Polish.ActAbbreviation:\n    expandInEachSection: true|rules.Polish.ActAbbreviation",
            """
                languages:
                  pl:
                    rules:
                      Polish.ActAbbreviation:
                        expandInEachSection: true|languages.pl.rules.Polish.ActAbbreviation\
                """
        }
    )
    void namesTheDocumentSettingForTheRetiredRuleSetting(String written) {
        int bar = written.indexOf('|');
        FailedRunException refused = assertThrows(
            FailedRunException.class, () -> new ConfigurationSchema().validated(
                new YamlText("version: " + new JarVersion().reported() + "\n" + written.substring(0, bar)).parsed()
            )
        );
        assertEquals(
            ("The configuration file sets expandInEachSection under %s; the setting is "
                + "document.expandInEachSection at the same level, where it governs "
                + "Terminology.Acronyms and Polish.ActAbbreviation together").formatted(written.substring(bar + 1)),
            refused.getMessage()
        );
    }

    @Test
    void inheritsAnExplicitOffStateAcrossANumericMapping() {
        RuleId rule = RuleId.of("Structure", "HeadingLength");
        EffectiveConfiguration configuration = this.of(
            "rules:\n  Structure.HeadingLength: off\nlanguages:\n  "
                + this.language.label() + ":\n    rules:\n      Structure.HeadingLength:\n        maxWords: 4"
        );
        assertFalse(configuration.enabled(rule));
        assertEquals(Optional.of(4), configuration.setting(rule));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2147483648", "4294967297", "999999999999999999999999999999", "true", "1.5"})
    void rejectsNumericLimitsOutsideTheRuntimeIntegerType(String value) {
        String written = "version: " + new JarVersion().reported()
            + "\nrules:\n  Structure.HeadingLength:\n    maxWords: " + value;
        assertThrows(
            FailedRunException.class, () -> new ConfigurationSchema().validated(new YamlText(written).parsed())
        );
        assertThrows(FailedRunException.class, () -> this.of(written).setting(RuleId.of("Structure", "HeadingLength")));
    }

    @Test
    void acceptsTheLargestRepresentableNumericLimit() {
        String written = "version: " + new JarVersion().reported()
            + "\nrules:\n  Structure.HeadingLength:\n    maxWords: 2147483647";
        assertDoesNotThrow(() -> new ConfigurationSchema().validated(new YamlText(written).parsed()));
        assertEquals(Optional.of(Integer.MAX_VALUE), this.of(written).setting(RuleId.of("Structure", "HeadingLength")));
    }

    private EffectiveConfiguration of(String written) {
        return new EffectiveConfiguration(new YamlText(written).parsed(), new RuleCatalog(), this.language);
    }
}
