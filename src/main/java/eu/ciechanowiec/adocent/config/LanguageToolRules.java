package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.Optional;

/**
 * What the configuration needs to know about the LanguageTool rules of this release.
 *
 * <p>The answers come from the LanguageTool version the JAR pins, which means from a started
 * engine. The seam is here so that the classes that read a configuration file can be exercised
 * against a stated set of rules rather than against whatever the pinned version happens to declare,
 * which is what keeps a test of configuration precedence a test of precedence.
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

    /**
     * Gives the category one LanguageTool rule of one language belongs to.
     *
     * <p>The category is asked per language because a rule declared for both does not always sit in
     * the same category in each, so a category entry that reached across languages would switch a
     * rule the document's own language never put there.
     *
     * @param upstreamId the identifier after the {@code LanguageTool.} prefix
     * @param language   the language of the document
     * @return the category name, or an empty result when the language declares no such rule
     */
    Optional<String> categoryOf(String upstreamId, Language language);
}
