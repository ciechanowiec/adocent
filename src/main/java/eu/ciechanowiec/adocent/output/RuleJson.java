package eu.ciechanowiec.adocent.output;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.config.RuleSelection;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.registry.RuleSetting;
import eu.ciechanowiec.adocent.registry.SettingValue;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Optional;
import tools.jackson.core.JsonGenerator;

/*
 * One rule of the effective registry written as one JSON object.
 *
 * Both languages are answered for every available rule, including a language where it is off or
 * cannot run, so reading the output tells an author what would happen in either language without running
 * the command twice. That is why the configuration is held here for each language rather than for
 * the one language some document happens to be written in.
 */
record RuleJson(RuleShape shape, RuleSelection english, RuleSelection polish) {

    private static final String ENABLED = "enabled";

    private static final String APPLICABLE = "applicable";

    private static final String EFFECTIVE_SETTINGS = "effectiveSettings";

    private static final String DEFAULT_SETTINGS = "defaultSettings";

    void written(JsonGenerator generator) {
        generator.writeStartObject();
        this.identity(generator);
        this.states(generator);
        this.settings(generator);
        this.prose(generator);
        generator.writeStringProperty("severity", this.shape().facts().severity().label());
        generator.writeEndObject();
    }

    private void identity(JsonGenerator generator) {
        RuleId identifier = this.shape().registered().id();
        generator.writeStringProperty("id", identifier.toString());
        generator.writeStringProperty("group", identifier.group());
        generator.writeStringProperty("name", identifier.name());
        generator.writeStringProperty("origin", this.shape().registered().origin().label());
        generator.writeArrayPropertyStart("languages");
        this.shape().registered().languages().stream()
            .map(Language::label)
            .sorted(Comparator.naturalOrder())
            .forEach(generator::writeString);
        generator.writeEndArray();
    }

    private void states(JsonGenerator generator) {
        RuleId identifier = this.shape().registered().id();
        generator.writeObjectPropertyStart(ENABLED);
        generator.writeBooleanProperty(Language.ENGLISH.label(), this.english().contains(identifier));
        generator.writeBooleanProperty(Language.POLISH.label(), this.polish().contains(identifier));
        generator.writeEndObject();
        generator.writeObjectPropertyStart(APPLICABLE);
        Arrays.stream(Language.values()).forEach(
            language -> generator.writeBooleanProperty(
                language.label(), this.shape().registered().appliesTo(language)
            )
        );
        generator.writeEndObject();
    }

    /*
     * A declared setting holds one built-in value per language, so the declaration is written as the
     * setting name against both of them rather than as one value that would have to pick a language.
     */
    private void settings(JsonGenerator generator) {
        generator.writeObjectPropertyStart(DEFAULT_SETTINGS);
        this.shape().facts().setting().ifPresent(setting -> declared(generator, setting));
        generator.writeEndObject();
        generator.writeObjectPropertyStart(EFFECTIVE_SETTINGS);
        this.resolved(generator, Language.ENGLISH, this.english().configuration());
        this.resolved(generator, Language.POLISH, this.polish().configuration());
        generator.writeEndObject();
    }

    private static void declared(JsonGenerator generator, RuleSetting setting) {
        generator.writeObjectPropertyStart(setting.name());
        value(generator, Language.ENGLISH.label(), setting.english());
        value(generator, Language.POLISH.label(), setting.polish());
        generator.writeEndObject();
    }

    private void resolved(
        JsonGenerator generator, Language language, EffectiveConfiguration configuration
    ) {
        generator.writeObjectPropertyStart(language.label());
        this.shape().facts().setting().ifPresent(
            setting -> value(
                generator, setting.name(), configuration.value(this.shape().registered().id()).orElseThrow()
            )
        );
        generator.writeEndObject();
    }

    private static void value(JsonGenerator generator, String name, SettingValue value) {
        switch (value) {
            case null -> throw new IllegalArgumentException("A reported setting requires a value");
            case SettingValue.Numeric number -> generator.writeNumberProperty(name, number.value());
            case SettingValue.Flag flag -> generator.writeBooleanProperty(name, flag.value());
        }
    }

    private void prose(JsonGenerator generator) {
        RuleProse written = this.shape().prose();
        write(generator, "summary", written.summary());
        write(generator, "rationale", written.rationale());
        write(generator, "reference", written.reference());
        write(generator, "failingExample", written.failingExample());
    }

    private static void write(JsonGenerator generator, String field, Optional<String> value) {
        value.ifPresentOrElse(
            written -> generator.writeStringProperty(field, written),
            () -> generator.writeNullProperty(field)
        );
    }
}
