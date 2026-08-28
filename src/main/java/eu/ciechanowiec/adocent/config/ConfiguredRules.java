package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.registry.EffectiveRegistry;
import java.util.Optional;
import java.util.function.Predicate;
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
 * <p>Applicability is asked of every kind of key. An entry that can never affect a document is the
 * same mistake whichever kind of rule it names, and the kind waved through is the kind the author is
 * told nothing about. A LanguageTool rule is asked of the language rather than of the release,
 * because the two languages declare different rules under the same identifiers.
 *
 * @param rules        the {@code rules} entry being checked
 * @param registry     the rules available to a lint run
 * @param languageTool what the pinned LanguageTool version declares
 */
record ConfiguredRules(JsonNode rules, EffectiveRegistry registry, LanguageToolRules languageTool) {

    private static final String LANGUAGE_TOOL_GROUP = "LanguageTool";

    private static final String LANGUAGE_TOOL_PREFIX = LANGUAGE_TOOL_GROUP + ".";

    private static final String CATEGORY_PREFIX = LANGUAGE_TOOL_PREFIX + "category.";

    void validated(Optional<Language> under) {
        this.rules().propertyNames().forEach(key -> this.checked(key, under));
    }

    private void checked(String key, Optional<Language> under) {
        if (key.startsWith(CATEGORY_PREFIX)) {
            this.category(key.substring(CATEGORY_PREFIX.length()), under);
        } else if (key.startsWith(LANGUAGE_TOOL_PREFIX)) {
            this.languageToolRule(key.substring(LANGUAGE_TOOL_PREFIX.length()), under);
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

    private void languageToolRule(String upstreamId, Optional<Language> under) {
        if (!this.languageTool().declares(upstreamId)) {
            throw new FailedRunException(
                "The configuration file names the unknown rule %s%s".formatted(
                    LANGUAGE_TOOL_PREFIX, upstreamId
                )
            );
        }
        this.applicable(
            RuleId.of(LANGUAGE_TOOL_GROUP, upstreamId),
            under,
            language -> this.languageTool().categoryOf(upstreamId, language).isPresent()
        );
    }

    private void registered(String key, Optional<Language> under) {
        RuleId identifier = RuleId.written(key).orElseThrow(() -> unknown(key));
        Predicate<Language> applies = this.registry().rule(identifier)
            .orElseThrow(() -> unknown(key))::appliesTo;
        this.applicable(identifier, under, applies);
    }

    private void applicable(RuleId identifier, Optional<Language> under, Predicate<Language> applies) {
        boolean covered = under.map(applies::test).orElse(Boolean.TRUE);
        if (!covered) {
            String written = under.map(Language::label).orElse("");
            throw new FailedRunException(
                ("The rule %s does not apply to %s, so the entry under languages.%s can never "
                    + "affect a document").formatted(identifier, written, written)
            );
        }
    }

    private static FailedRunException unknown(String key) {
        return new FailedRunException(
            "The configuration file names the unknown rule %s".formatted(key)
        );
    }
}
