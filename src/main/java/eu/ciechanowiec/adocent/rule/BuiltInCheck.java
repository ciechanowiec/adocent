package eu.ciechanowiec.adocent.rule;

import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import java.util.List;

/**
 * One rule of the eleven closed groups, ready to run against a document.
 *
 * <p>A built-in rule answers the same two questions a custom rule answers, and answers them in the
 * same terms: which rule it is, and what it objects to in one document. What it does not answer is
 * anything the catalog already fixes. The declared languages, the severity and the prose of a
 * built-in rule are read from the catalog resource rather than from the class, so a rule and its
 * catalog entry cannot drift into two different descriptions of the same check.
 *
 * <p>A rule that reads a numeric setting is built with the effective configuration of the run, so
 * the value it reads is the value the project repository resolved rather than a figure written into
 * the check.
 *
 * <p>Most built-in rules implement this interface directly, because they read native facts of the
 * parse, mainly through the author-wording view, which masks bibliography metadata by the native
 * source records, and through the helpers built on it. A rule that needs only the public view of the
 * document, which is what a custom rule reads, is a {@link DocumentCheck}.
 */
public interface BuiltInCheck {

    /**
     * Gives the rule ID the catalog carries this rule under.
     *
     * @return the rule ID
     */
    RuleId id();

    /**
     * Checks one document with the native facts of its parse at hand.
     *
     * @param parsed the parsed document and its native facts, which the rule reads and never changes
     * @return the findings the rule raises, in the order it raises them
     */
    List<Finding> findings(ParsedDocument parsed);
}
