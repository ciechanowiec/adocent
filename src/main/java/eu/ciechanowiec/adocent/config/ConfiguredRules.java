package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.registry.EffectiveRegistry;
import eu.ciechanowiec.adocent.registry.Language;
import eu.ciechanowiec.adocent.registry.RuleId;
import java.util.Optional;
import tools.jackson.databind.JsonNode;

/**
 * The rule entries of one {@code rules} mapping.
 *
 * <p>The configuration schema already fixes the shape of an entry: which keys are allowed, that a
 * value is a toggle or a settings mapping, and that a rule declaring no setting takes only a toggle.
 * What the schema cannot know is checked here, because it depends on the release rather than on the
 * file: whether a LanguageTool rule exists in the pinned version, whether a custom rule was compiled
 * from this repository, and whether an entry written under a language could ever affect a document of
 * that language.
 *
 * @param rules        the {@code rules} entry being checked
 * @param registry     the rules available to a lint run
 * @param languageTool what the pinned LanguageTool version declares
 */
record ConfiguredRules(JsonNode rules, EffectiveRegistry registry, LanguageToolRules languageTool) {

    private static final String CATEGORY_PREFIX = "LanguageTool.category.";

    private static final String LANGUAGE_TOOL_PREFIX = "LanguageTool.";

    void validated(Optional<Language> under) {
        this.rules().propertyNames().forEach(key -> this.checked(key, under));
    }

    private void checked(String key, Optional<Language> under) {
        if (key.startsWith(CATEGORY_PREFIX)) {
            this.category(key.substring(CATEGORY_PREFIX.length()), under);
        } else if (key.startsWith(LANGUAGE_TOOL_PREFIX)) {
            this.languageToolRule(key.substring(LANGUAGE_TOOL_PREFIX.length()));
        } else {
            this.registered(key, under);
        }
    }

    private void category(String category, Optional<Language> under) {
        boolean covered = under.map(language -> this.languageTool().covers(category, language))
            .orElse(Boolean.TRUE);
        if (!covered) {
            throw new FailedRunException(
                ("The LanguageTool category %s holds no rule for %s, so the entry can never affect "
                    + "a document").formatted(category, under.map(Language::label).orElse(""))
            );
        }
    }

    private void languageToolRule(String upstreamId) {
        if (!this.languageTool().declares(upstreamId)) {
            throw new FailedRunException(
                "The configuration file names the unknown rule %s%s".formatted(
                    LANGUAGE_TOOL_PREFIX, upstreamId
                )
            );
        }
    }

    private void registered(String key, Optional<Language> under) {
        RuleId identifier = RuleId.written(key)
            .orElseThrow(() -> unknown(key));
        if (this.registry().originOf(identifier).isEmpty()) {
            throw unknown(key);
        }
        under.ifPresent(language -> this.applicable(identifier, language));
    }

    private void applicable(RuleId identifier, Language language) {
        boolean applies = this.registry().catalog().rule(identifier)
            .map(rule -> rule.appliesTo(language))
            .orElse(Boolean.TRUE);
        if (!applies) {
            throw new FailedRunException(
                ("The rule %s does not apply to %s, so the entry under languages.%s can never "
                    + "affect a document").formatted(identifier, language.label(), language.label())
            );
        }
    }

    private static FailedRunException unknown(String key) {
        return new FailedRunException(
            "The configuration file names the unknown rule %s".formatted(key)
        );
    }
}
