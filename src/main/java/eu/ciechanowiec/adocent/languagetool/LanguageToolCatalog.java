package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.languagetool.rules.Rule;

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
    private static final Map<Language, Map<String, LanguageToolRule>> READ = new ConcurrentHashMap<>();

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
