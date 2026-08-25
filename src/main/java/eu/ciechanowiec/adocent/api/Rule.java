package eu.ciechanowiec.adocent.api;

import java.util.List;

/**
 * One named check adocent can run against a document.
 *
 * <p>A custom rule of a project repository implements this interface in one public final class with
 * a public constructor taking no arguments, and adocent compiles and loads the class on every run. A
 * rule reads the parsed document and answers with the findings it raises, in the order it raises
 * them. It writes nothing and reports nothing itself, because adocent decides what reaches the
 * command output after suppressions have been applied.
 */
public interface Rule {

    /**
     * Gives everything the rule declares about itself.
     *
     * @return the descriptor of the rule
     */
    RuleDescriptor descriptor();

    /**
     * Checks one document.
     *
     * @param document the parsed document, which the rule reads and never changes
     * @return the findings the rule raises, in the order it raises them
     */
    List<Finding> check(Document document);
}
