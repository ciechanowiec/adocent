package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.registry.EffectiveRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import tools.jackson.databind.JsonNode;

/**
 * The checks a configuration file passes before any of it is used.
 *
 * <p>The actions run in the order the specification lists them, and each one assumes the ones before
 * it succeeded. That is why the schema is checked before anything reads a value out of the file: a
 * check written against a shape the schema already guaranteed does not have to guard the shape again.
 *
 * @param configuration the parsed configuration file
 * @param registry      the rules available to a lint run
 * @param languageTool  what the pinned LanguageTool version declares
 */
public record ConfigurationValidation(
    JsonNode configuration, EffectiveRegistry registry, LanguageToolRules languageTool
) {

    private static final String DOCUMENT = "document";

    private static final String RULES = "rules";

    /**
     * Performs every configuration validation action after parsing, in order.
     *
     * @param repository the project repository a configured path has to stay inside
     * @throws FailedRunException when any action refuses the configuration
     */
    public void validated(ProjectRepository repository) {
        new ConfigurationSchema().validated(this.configuration());
        this.version();
        this.fragments();
        this.rules();
        this.paths(repository);
    }

    private void version() {
        new ConfiguredVersion(this.configuration()).validated();
    }

    private void fragments() {
        this.documentEntries().forEach(entry -> new DocumentFragments(entry).validated());
    }

    private void rules() {
        Optional.ofNullable(this.configuration().get(RULES)).ifPresent(
            entry -> this.checked(entry, Optional.empty())
        );
        for (Language language : Language.values()) {
            this.languageEntry(language)
                .map(entry -> entry.get(RULES))
                .ifPresent(entry -> this.checked(entry, Optional.of(language)));
        }
    }

    private void checked(JsonNode entry, Optional<Language> under) {
        new ConfiguredRules(entry, this.registry(), this.languageTool()).validated(under);
    }

    private void paths(ProjectRepository repository) {
        new ConfiguredConversion(this.configuration()).validated(repository);
    }

    private List<JsonNode> documentEntries() {
        List<JsonNode> found = new ArrayList<>();
        Optional.ofNullable(this.configuration().get(DOCUMENT)).ifPresent(found::add);
        for (Language language : Language.values()) {
            this.languageEntry(language).map(entry -> entry.get(DOCUMENT)).ifPresent(found::add);
        }
        return List.copyOf(found);
    }

    private Optional<JsonNode> languageEntry(Language language) {
        return Optional.ofNullable(this.configuration().get("languages"))
            .map(languages -> languages.get(language.label()));
    }
}
