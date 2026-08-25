package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.registry.Language;

/*
 * A stand-in until the slice that embeds the LanguageTool engine arrives. Resolving an upstream rule
 * identifier needs the pinned LanguageTool version, which this build does not carry, so every
 * identifier the configuration schema accepts by form is accepted here by name as well. The slice
 * that embeds the engine replaces this with resolution against that version, at which point an
 * unknown identifier and a category holding no rule for a language both stop the run.
 */
final class EmbeddedLanguageToolRules implements LanguageToolRules {

    @Override
    public boolean declares(String upstreamId) {
        return !upstreamId.isEmpty();
    }

    @Override
    public boolean covers(String category, Language language) {
        return this.declares("%s.%s".formatted(category, language.label()));
    }
}
