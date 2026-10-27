package eu.ciechanowiec.adocent.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.JarVersion;
import eu.ciechanowiec.adocent.host.YamlText;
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
                    "version: " + new JarVersion().reported()
                        + "\nrules:\n  Terminology.Acronyms:\n    expandInEachSection: " + value
                ).parsed()
            )
        );
        assertEquals(
            Optional.of(Boolean.valueOf(value)), this.of(
                "rules:\n  Terminology.Acronyms:\n    expandInEachSection: " + value
            ).flag(ACRONYMS)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "1", "1.0", "'false'", "'true'", "on", "off", "null", "[]", "{}"})
    void rejectsEveryNonBooleanPolicyValue(String value) {
        String written = "version: " + new JarVersion().reported()
            + "\nrules:\n  Terminology.Acronyms:\n    expandInEachSection: " + value;
        assertThrows(
            FailedRunException.class, () -> new ConfigurationSchema().validated(new YamlText(written).parsed())
        );
        assertThrows(FailedRunException.class, () -> this.of(written).flag(ACRONYMS));
    }

    @Test
    void keepsBooleanAndNumericDefaultsDistinct() {
        EffectiveConfiguration configuration = this.of("rules: {}");
        assertEquals(Optional.of(true), configuration.flag(ACRONYMS));
        assertEquals(Optional.of(false), configuration.flag(RuleId.of("Polish", "ActAbbreviation")));
        assertEquals(Optional.empty(), configuration.setting(ACRONYMS));
        assertEquals(Optional.empty(), configuration.flag(RuleId.of("Readability", "Index")));
        assertEquals(Optional.empty(), configuration.flag(RuleId.of("Markup", "NoDashes")));
    }

    @Test
    void inheritsAnExplicitOffStateAcrossABooleanMapping() {
        EffectiveConfiguration configuration = this.of(
            "rules:\n  Terminology.Acronyms: off\nlanguages:\n  "
                + this.language.label()
                + ":\n    rules:\n      Terminology.Acronyms:\n        expandInEachSection: false"
        );
        assertFalse(configuration.enabled(ACRONYMS));
        assertEquals(Optional.of(false), configuration.flag(ACRONYMS));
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

    @Test
    void inheritsTheBooleanSettingAcrossAnExplicitOnState() {
        EffectiveConfiguration configuration = this.of(
            "rules:\n  Terminology.Acronyms:\n    expandInEachSection: false"
                + "\nlanguages:\n  " + this.language.label() + ":\n    rules:\n      Terminology.Acronyms: on"
        );
        assertTrue(configuration.enabled(ACRONYMS));
        assertEquals(Optional.of(false), configuration.flag(ACRONYMS));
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
