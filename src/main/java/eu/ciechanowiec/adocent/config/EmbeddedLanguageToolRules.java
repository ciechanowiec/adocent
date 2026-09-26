package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCatalog;
import eu.ciechanowiec.adocent.languagetool.LanguageToolRule;
import java.util.Arrays;
import java.util.Optional;

/*
 * The answers of the LanguageTool version this build pins, read off the catalog of each language.
 *
 * A rule is declared when either language declares it, because a configuration file writes a rule
 * entry at the top level as readily as under a language and a rule that only Polish declares is a
 * rule all the same. A category, by contrast, is asked of one language, because that is the question
 * the configuration is validating: whether the entry can affect a document written in it.
 */
final class EmbeddedLanguageToolRules implements LanguageToolRules {

    @Override
    public boolean declares(String upstreamId) {
        return Arrays.stream(Language.values())
            .anyMatch(language -> this.categoryOf(upstreamId, language).isPresent());
    }

    @Override
    public boolean covers(String category, Language language) {
        return new LanguageToolCatalog(language).covers(category);
    }

    @Override
    public Optional<String> categoryOf(String upstreamId, Language language) {
        return new LanguageToolCatalog(language).rule(upstreamId).map(LanguageToolRule::category);
    }
}
