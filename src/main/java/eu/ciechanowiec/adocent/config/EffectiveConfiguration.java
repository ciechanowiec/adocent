package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.registry.BuiltInRule;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import eu.ciechanowiec.adocent.registry.RuleSetting;
import eu.ciechanowiec.adocent.registry.SettingValue;
import java.util.Optional;
import tools.jackson.databind.JsonNode;

/**
 * The configuration values that apply to one document.
 *
 * <p>Every value is resolved on its own, through the same three places in the same order: the entry
 * for the document's language, then the shared top-level entry, then the built-in value. Resolving
 * each value independently is what lets a rule be switched on in one place while its setting comes
 * from another, and it is why a required document fragment is always taken whole from one place
 * rather than joined across two.
 *
 * @param configuration the parsed configuration file
 * @param catalog       the built-in rules the JAR carries
 * @param language      the language of the document
 * @param languageTool  what the pinned LanguageTool version declares
 */
public record EffectiveConfiguration(
    JsonNode configuration, RuleCatalog catalog, Language language, LanguageToolRules languageTool
) {

    private static final String DOCUMENT = "document";

    private static final String RULES = "rules";

    private static final String EXPANSION = "expandInEachSection";

    private static final String OFF = "off";

    private static final String LANGUAGE_TOOL = "LanguageTool";

    /**
     * Asks the pinned LanguageTool version of this release.
     *
     * @param configuration the parsed configuration file
     * @param catalog       the built-in rules the JAR carries
     * @param language      the language of the document
     */
    public EffectiveConfiguration(JsonNode configuration, RuleCatalog catalog, Language language) {
        this(configuration, catalog, language, new EmbeddedLanguageToolRules());
    }

    /**
     * Resolves one required document fragment.
     *
     * @param key the fragment name under {@code document}
     * @return the fragment that applies to the document
     */
    public Optional<String> fragment(String key) {
        return this.entry(DOCUMENT, key)
            .map(JsonNode::asString)
            .map(DocumentFragments::normalized)
            .or(() -> new BuiltInDefaults().fragment(key));
    }

    /**
     * Resolves whether one rule runs against the document.
     *
     * <p>A LanguageTool rule can be addressed by its own ID and by the category it sits in, and the
     * two are read in that order, so a rule named outright keeps the setting it was named with even
     * where its category says otherwise. Each of the two is itself read for the document's language
     * before the shared entry, which is the order every other value here follows.
     *
     * <p>A rule that none of those entries names falls to the state the specification ships it in,
     * which is on for all but the few rules {@link DefaultRuleState} names.
     *
     * @param identifier the rule ID
     * @return whether the rule is enabled for the document
     */
    public boolean enabled(RuleId identifier) {
        return this.atLanguage(RULES, identifier.toString()).filter(JsonNode::isString)
            .or(() -> this.atTopLevel(RULES, identifier.toString()).filter(JsonNode::isString))
            .or(() -> this.category(identifier))
            .map(EffectiveConfiguration::switchedOn)
            .orElseGet(() -> new DefaultRuleState(identifier).on());
    }

    /*
     * The seam is asked only about the group whose categories exist, so a run that checks nothing
     * but built-in rules never starts an engine to find out that they have no category.
     */
    private Optional<JsonNode> category(RuleId identifier) {
        return Optional.of(identifier)
            .filter(named -> LANGUAGE_TOOL.equals(named.group()))
            .flatMap(named -> this.languageTool().categoryOf(named.name(), this.language()))
            .flatMap(named -> this.entry(RULES, "LanguageTool.category.%s".formatted(named)));
    }

    private Optional<JsonNode> entry(String section, String key) {
        return this.atLanguage(section, key).or(() -> this.atTopLevel(section, key));
    }

    private static boolean switchedOn(JsonNode entry) {
        return !OFF.equals(entry.asString());
    }

    /**
     * Resolves the numeric setting of one rule.
     *
     * @param identifier the rule ID
     * @return the value of the rule's declared setting, or an empty result for a rule that declares
     *         none
     */
    public Optional<Integer> setting(RuleId identifier) {
        return this.value(identifier).filter(SettingValue.Numeric.class::isInstance)
            .map(SettingValue.Numeric.class::cast).map(SettingValue.Numeric::value);
    }

    /**
     * Resolves whether short forms are introduced again in each top-level section.
     *
     * <p>The one value governs acronyms and act abbreviations together, so a document never mixes the
     * two modes. A document that declares {@code false} introduces each short form once.
     *
     * @return whether each top-level section repeats the introductions, which is the built-in value
     */
    public boolean expandInEachSection() {
        return this.entry(DOCUMENT, EXPANSION).map(JsonNode::asBoolean).orElse(true);
    }

    /**
     * Resolves the declared setting without changing its type.
     *
     * @param identifier the rule ID
     * @return the setting, or nothing when the rule declares none
     */
    public Optional<SettingValue> value(RuleId identifier) {
        return this.catalog().rule(identifier).flatMap(BuiltInRule::setting)
            .map(declared -> this.assigned(identifier, declared).orElseGet(() -> declared.builtInFor(this.language())));
    }

    private Optional<SettingValue> assigned(RuleId identifier, RuleSetting declared) {
        return this.atLanguage(RULES, identifier.toString())
            .map(entry -> entry.get(declared.name()))
            .or(() -> this.atTopLevel(RULES, identifier.toString()).map(entry -> entry.get(declared.name())))
            .map(value -> SettingValue.read(declared.type(), value));
    }

    private Optional<JsonNode> atLanguage(String section, String key) {
        return Optional.ofNullable(this.configuration().get("languages"))
            .map(languages -> languages.get(this.language().label()))
            .map(entry -> entry.get(section))
            .map(entry -> entry.get(key));
    }

    private Optional<JsonNode> atTopLevel(String section, String key) {
        return Optional.ofNullable(this.configuration().get(section))
            .map(entry -> entry.get(key));
    }
}
