package eu.ciechanowiec.adocent.registry;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import java.util.Set;

/**
 * One rule of the effective registry, named together with where it came from and what it applies to.
 *
 * <p>The languages are carried here rather than looked up per origin, because a rule that can never
 * affect a document of one language is a rule an entry written under that language can never reach,
 * and that is the same question whatever wrote the rule. A registry holding the languages of only the
 * origins it happens to know in full would answer it for those and wave the rest through.
 *
 * @param id        the rule ID
 * @param origin    where the rule came from
 * @param languages the languages the rule declares itself for
 */
public record RegisteredRule(RuleId id, RuleOrigin origin, Set<Language> languages) {

    /**
     * Copies the languages so that the rule stays the rule it was registered as.
     */
    public RegisteredRule {
        languages = Set.copyOf(languages);
    }

    @Override
    public Set<Language> languages() {
        return Set.copyOf(this.languages);
    }

    /**
     * Says whether the rule can run against a document of one language.
     *
     * @param language the language of the document
     * @return whether the rule applies to that language
     */
    public boolean appliesTo(Language language) {
        return this.languages().contains(language);
    }
}
