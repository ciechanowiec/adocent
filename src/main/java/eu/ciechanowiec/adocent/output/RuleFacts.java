package eu.ciechanowiec.adocent.output;

import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.Severity;
import eu.ciechanowiec.adocent.registry.RuleSetting;
import java.util.Optional;
import java.util.Set;

/*
 * What a rule fixes about itself, whatever a project repository configures.
 *
 * A built-in rule states its applicability as one word and a custom rule states it as a set, so both
 * are read into the set here and the output states applicability one way for every origin.
 */
record RuleFacts(Set<Language> languages, Severity severity, Optional<RuleSetting> setting) {

    RuleFacts {
        languages = Set.copyOf(languages);
    }

    @Override
    public Set<Language> languages() {
        return Set.copyOf(this.languages);
    }

    boolean appliesTo(Language language) {
        return this.languages().contains(language);
    }
}
