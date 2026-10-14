package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.airness.Justification;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.languagetool.Tag;
import org.languagetool.rules.Rule;
import org.languagetool.rules.patterns.RepeatedPatternRuleTransformer.RepeatedPatternRule;

/**
 * Every LanguageTool rule this release exposes for one language.
 *
 * <p>One kind of rule is left out, and only that one: a rule filed outside the categories
 * {@link LanguageToolCategories} names. Everything else the engine declares is here, including the
 * rules LanguageTool ships switched off.
 *
 * <p>A premium rule, whose implementation the open source artifacts do not carry, and a server-only
 * rule, which answers by calling a remote service that adocent runs no part of, are absent from the
 * pinned artifacts rather than filtered out of them. A test holds the engine to that, so a release
 * that started shipping either kind would fail this build instead of quietly changing what a run
 * does, which a filter here would have let it do.
 *
 * <p>A language declares the same identifier more than once, because one identifier can be
 * implemented by several patterns. The catalog states each identifier once, keeping the first
 * declaration, so that a rule ID names one rule of the effective registry exactly as it does for
 * every other origin.
 *
 * @param language the language whose rules the catalog states
 */
public record LanguageToolCatalog(Language language) {

    /*
     * The catalog of a language is derived from a pinned artifact, so it is the same for every run
     * in this process. Reading it once keeps the cost off the callers that ask about one rule at a
     * time, of which the effective registry output alone has several thousand.
     */
    @SuppressWarnings("AirnessStaticStateIsBounded")
    @Justification("Keyed by the language enum, so bounded by its constants")
    private static final Map<Language, Map<String, LanguageToolRule>> READ = new ConcurrentHashMap<>();

    @SuppressWarnings("AirnessStaticStateIsBounded")
    @Justification("Keyed by the language enum, so bounded by its constants")
    private static final Map<Language, Set<RuleId>> AVAILABLE = new ConcurrentHashMap<>();

    /*
     * These families emit only entry-specific IDs, none of which has a catalog projection.
     * The two replacement families with reviewed projections remain available under their parent.
     */
    private static final Set<String> UNPROJECTED = Set.of("EN_DIACRITICS_REPLACE_ORTHOGRAPHY", "EN_COMPOUNDS");

    /**
     * Gives the identities that can produce findings under the normal checking policy.
     *
     * <p>The engine supplies category and exact-pattern activation. DEFAULT level also filters
     * picky patterns, including the output patterns of a repeated-rule wrapper. The pinned
     * artifacts declare no goal-specific tone rules, a boundary checked against both engines.
     * This reads only metadata from the engine linting already starts and analyzes no text.
     *
     * @return the available rule IDs of this language, each stated once
     */
    public Set<RuleId> available() {
        return AVAILABLE.computeIfAbsent(this.language(), LanguageToolCatalog::available);
    }

    private static Set<RuleId> available(Language language) {
        return new LanguageToolEngine().startedFor(language).getAllActiveRules().stream()
            .filter(LanguageToolCatalog::exposed)
            .filter(LanguageToolCatalog::normal)
            .filter(rule -> !UNPROJECTED.contains(rule.getId()))
            .map(LanguageToolRule::of)
            .map(LanguageToolRule::id)
            .collect(Collectors.toUnmodifiableSet());
    }

    private static boolean normal(Rule rule) {
        return normalLevel(rule) && (!(rule instanceof RepeatedPatternRule repeated)
            || repeated.getWrappedRules().stream().anyMatch(LanguageToolCatalog::normalLevel));
    }

    private static boolean normalLevel(Rule rule) {
        return !rule.hasTag(Tag.picky);
    }

    /**
     * Gives every rule of the language, in the order the engine declares them.
     *
     * @return the rules of the language, each identifier stated once
     */
    public List<LanguageToolRule> rules() {
        return List.copyOf(this.byId().values());
    }

    /**
     * Looks a rule up by the identifier LanguageTool declares it under.
     *
     * @param upstreamId the identifier after the {@code LanguageTool.} prefix
     * @return the rule, or an empty result when this release declares no rule under that identifier
     */
    public Optional<LanguageToolRule> rule(String upstreamId) {
        return Optional.ofNullable(this.byId().get(upstreamId));
    }

    /**
     * Says whether a LanguageTool category holds at least one rule of the language.
     *
     * @param category the category name after the {@code LanguageTool.category.} prefix
     * @return whether the category can affect a document of this language
     */
    public boolean covers(String category) {
        return this.byId().values().stream()
            .anyMatch(rule -> rule.category().equals(category));
    }

    private Map<String, LanguageToolRule> byId() {
        return READ.computeIfAbsent(this.language(), LanguageToolCatalog::read);
    }

    private static Map<String, LanguageToolRule> read(Language language) {
        return Collections.unmodifiableMap(
            new LanguageToolEngine().startedFor(language).getAllRules().stream()
                .filter(LanguageToolCatalog::exposed)
                .map(LanguageToolRule::of)
                .collect(
                    Collectors.toMap(
                        LanguageToolRule::upstreamId,
                        Function.identity(),
                        (declared, _) -> declared,
                        LinkedHashMap::new
                    )
                )
        );
    }

    private static boolean exposed(Rule declared) {
        return new LanguageToolCategories().holds(declared.getCategory().getId().toString());
    }
}
