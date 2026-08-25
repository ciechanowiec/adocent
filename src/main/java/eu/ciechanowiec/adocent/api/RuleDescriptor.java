package eu.ciechanowiec.adocent.api;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.Set;

/**
 * Everything a custom rule declares about itself.
 *
 * <p>A descriptor is what makes a custom rule readable in {@code adocent rules} beside a built-in
 * one: the same identity, the same declared languages, and the same three pieces of prose. It
 * declares no setting, which is why a custom rule takes only {@code on} or {@code off}, and it
 * declares no severity, because every custom rule raises findings of error severity.
 *
 * @param id             the rule ID, which is {@code Project.<RuleName>} for a custom rule
 * @param languages      the languages the rule applies to, at least one
 * @param summary        what the rule flags
 * @param rationale      why the rule is worth running
 * @param failingExample one piece of text the rule rejects
 */
public record RuleDescriptor(
    RuleId id, Set<Language> languages, String summary, String rationale, String failingExample
) {

    /**
     * Refuses a descriptor that leaves any of its declarations empty.
     *
     * @throws FailedRunException when a language is not declared or a declared string is blank
     */
    public RuleDescriptor {
        languages = Set.copyOf(languages);
        if (languages.isEmpty()) {
            throw refusal(id, "declares no language");
        }
        if (summary.isBlank() || rationale.isBlank() || failingExample.isBlank()) {
            throw refusal(id, "leaves a summary, a rationale or a failing example blank");
        }
    }

    private static FailedRunException refusal(RuleId id, String fault) {
        return new FailedRunException("The rule descriptor of %s %s".formatted(id, fault));
    }

    @Override
    public Set<Language> languages() {
        return Set.copyOf(this.languages);
    }

    /**
     * Says whether the rule can run against a document of one language.
     *
     * @param language the language of the document
     * @return whether the rule declares that language
     */
    public boolean appliesTo(Language language) {
        return this.languages().contains(language);
    }
}
