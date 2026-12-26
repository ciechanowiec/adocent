package eu.ciechanowiec.adocent.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.YamlText;
import eu.ciechanowiec.adocent.host.resource.JarVersion;
import eu.ciechanowiec.adocent.host.resource.SettingDefinition;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class ConfiguredConversionTest {

    private static final String PROFILE = "external";

    @ParameterizedTest
    @CsvSource({"'', FLOATING", "'convert: {}', FLOATING", "floating, FLOATING", "end, END"})
    void resolvesFootnotePlacement(String value, FootnotePlacement expected) {
        String yaml = value.isEmpty() || value.contains(":") ? value : "convert:\n  footnotes: " + value;
        JsonNode configuration = new YamlText("version: " + new JarVersion().reported() + "\n" + yaml).parsed();
        new ConfigurationSchema().validated(configuration);
        assertEquals(expected, new ConfiguredConversion(configuration).footnotes());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "convert: {}"})
    void takesTheOmittedExportSettingsFromTheConfigurationSchema(String yaml) {
        ConfiguredConversion conversion = new ConfiguredConversion(validated(yaml));
        assertEquals(
            new SettingDefinition("convert", "footnotes").defaultValue().asString(),
            conversion.footnotes().name().toLowerCase(Locale.ROOT)
        );
        assertEquals(
            new SettingDefinition("convert", "includeAbout").defaultValue().asBoolean(), conversion.includeAbout()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"chapter", "FLOATING", "true", "1", "null", "[]", "{}", "\"\""})
    void refusesUnsupportedFootnotePlacement(String value) {
        JsonNode configuration = new YamlText(
            "version: " + new JarVersion().reported() + "\nconvert:\n  footnotes: " + value
        ).parsed();
        assertThrows(FailedRunException.class, () -> new ConfigurationSchema().validated(configuration));
    }

    @ParameterizedTest
    @CsvSource({"'', false", "'convert: {}', false", "'true', true", "'false', false"})
    void includesAboutOnlyWhenExplicitlyEnabled(String value, boolean expected) {
        String yaml = value.isEmpty() || value.contains(":") ? value : "convert:\n  includeAbout: " + value;
        JsonNode configuration = new YamlText("version: " + new JarVersion().reported() + "\n" + yaml).parsed();
        new ConfigurationSchema().validated(configuration);
        assertEquals(expected, new ConfiguredConversion(configuration).includeAbout());
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"true\"", "on", "1", "null", "[]", "{}"})
    void refusesAnIncludeAboutValueThatIsNotABoolean(String value) {
        JsonNode configuration = new YamlText(
            "version: " + new JarVersion().reported() + "\nconvert:\n  includeAbout: " + value
        ).parsed();
        assertThrows(FailedRunException.class, () -> new ConfigurationSchema().validated(configuration));
    }

    @Test
    void readsTheProfilesInTheOrderTheConfigurationFileDeclaresThem() {
        JsonNode configuration = validated(
            """
                convert:
                  profiles:
                    external:
                      attributes:
                        external: ""
                        revdate: October 2026
                    a1-draft:
                      attributes: {}
                """
        );
        assertEquals(
            List.of(
                new ConversionProfile(PROFILE, Map.of(PROFILE, "", "revdate", "October 2026")),
                new ConversionProfile("a1-draft", Map.of())
            ),
            new ConfiguredConversion(configuration).profiles()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "convert: {}", "convert:\n  profiles: {}"})
    void readsNoProfileWhereTheConfigurationFileDeclaresNone(String yaml) {
        assertEquals(List.of(), new ConfiguredConversion(validated(yaml)).profiles());
    }

    @Test
    void namesEveryOutputOfAProfileWithAHyphenAndTheName() {
        assertEquals("-external", new ConversionProfile(PROFILE, Map.of()).suffix());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "External", "\"a b\"", "\"../x\"", "-x", "x-", "a--b", "a.b", "a_b", "\"\"", "\"a/b\"",
            "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
        }
    )
    void refusesAProfileNameThatIsNotSafeInAFileName(String name) {
        FailedRunException refused = assertThrows(
            FailedRunException.class,
            () -> validated("convert:\n  profiles:\n    " + name + ":\n      attributes: {}\n")
        );
        assertTrue(String.valueOf(refused.getMessage()).contains("/convert/profiles"), refused.getMessage());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"x", "x1", "2026", "a-b-c", "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"}
    )
    void acceptsAProfileNameOfLowercaseLettersAndDigitsJoinedByHyphens(String name) {
        assertEquals(
            List.of(name),
            new ConfiguredConversion(validated("convert:\n  profiles:\n    " + name + ":\n      attributes: {}\n"))
                .profiles().stream().map(ConversionProfile::name).toList()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.0", "1", "true", "null", "[]", "{}", "on@", "\"draft@\""})
    void refusesAnAttributeValueThatIsNoStringOrEndsWithTheSoftSetMark(String value) {
        assertThrows(
            FailedRunException.class,
            () -> validated(profiled("revnumber: " + value))
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"1.0\"", "on", "\"\"", "\"a@b\"", "\"@\\\\ \""})
    void acceptsAnyStringValueNotEndingWithTheSoftSetMark(String value) {
        assertEquals(1, new ConfiguredConversion(validated(profiled("revnumber: " + value))).profiles().size());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "pdf-theme", "pdf-themesdir", "pdf-fontsdir", "adocent-footnotes", "adocent-anything", "\"a b\"",
            "\"-x\"", "\"x!\"", "\"x@\"", "\"\""
        }
    )
    void refusesAnAttributeNameTheConversionOwnsOrThatNamesNoAttribute(String name) {
        assertThrows(FailedRunException.class, () -> validated(profiled(name + ": \"\"")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"revdate", "external", "toc-title", "_hidden", "pdf-page-size", "x1"})
    void acceptsAnAttributeNameTheConversionLeavesToTheDocument(String name) {
        assertEquals(
            Map.of(name, ""),
            new ConfiguredConversion(validated(profiled(name + ": \"\""))).profiles().getFirst().attributes()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "{}", "{theme: book.yml}", "{attributes: {}, theme: book.yml}", "{attributes: []}", "[]", "\"\""
        }
    )
    void refusesAProfileHoldingAnythingButItsAttributes(String profile) {
        assertThrows(
            FailedRunException.class,
            () -> validated("convert:\n  profiles:\n    external: " + profile + "\n")
        );
    }

    private static String profiled(String attribute) {
        return "convert:\n  profiles:\n    external:\n      attributes:\n        " + attribute + "\n";
    }

    private static JsonNode validated(String yaml) {
        JsonNode configuration = new YamlText("version: " + new JarVersion().reported() + "\n" + yaml).parsed();
        new ConfigurationSchema().validated(configuration);
        return configuration;
    }
}
