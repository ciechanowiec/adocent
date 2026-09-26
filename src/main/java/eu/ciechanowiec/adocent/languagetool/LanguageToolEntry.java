package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * One LanguageTool rule as the effective registry states it, across both languages.
 *
 * <p>A rule ID names one rule of the registry whatever the document language is, but LanguageTool
 * declares some identifiers for both languages and describes them differently in each. The entry
 * therefore states the languages the rule applies to as a set, and states the description of one of
 * them, so that the registry answers with one rule rather than with two rules sharing a name.
 *
 * @param rule      the rule as one language declares it
 * @param languages the languages that declare a rule under this identifier
 */
public record LanguageToolEntry(LanguageToolRule rule, Set<Language> languages) {

    /**
     * Copies the languages so that the entry stays the entry it was built as.
     */
    public LanguageToolEntry {
        languages = Set.copyOf(languages);
    }

    @Override
    public Set<Language> languages() {
        return Set.copyOf(this.languages);
    }

    /*
     * The rule of the entry that was built first is kept, and the languages of both are taken. Which
     * one was first is decided by the order the languages are declared in rather than by anything
     * LanguageTool does, so the description a shared identifier is stated with is the same in every
     * run.
     */
    LanguageToolEntry joined(LanguageToolEntry later) {
        return new LanguageToolEntry(
            this.rule(),
            Stream.concat(this.languages().stream(), later.languages().stream())
                .collect(Collectors.toUnmodifiableSet())
        );
    }
}
