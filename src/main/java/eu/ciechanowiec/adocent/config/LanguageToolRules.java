package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.registry.Language;

/**
 * What the configuration needs to know about the LanguageTool rules of this release.
 *
 * <p>The answers come from the LanguageTool version the JAR pins, which the slice that embeds the
 * engine supplies. Configuration validation is written against this seam so that reading a
 * configuration file never depends on starting an engine.
 */
public interface LanguageToolRules {

    /**
     * Says whether LanguageTool declares a rule under the given upstream identifier.
     *
     * @param upstreamId the identifier after the {@code LanguageTool.} prefix
     * @return whether the pinned LanguageTool version declares that rule
     */
    boolean declares(String upstreamId);

    /**
     * Says whether a LanguageTool category holds at least one rule for one language.
     *
     * @param category the category name after the {@code LanguageTool.category.} prefix
     * @param language the language the entry is written under
     * @return whether the category can affect a document of that language
     */
    boolean covers(String category, Language language);
}
