package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * The batch of prose rules that read a sentence through a model rather than through a pattern.
 *
 * <p>The rules read the parts of speech the grammar engine gives the words of a sentence.
 * They retain their separate grammatical predicates and source scopes.
 */
record AnalyzedChecks() {

    /**
     * Gives every rule of the batch.
     *
     * @return the rules, each ready to read a document
     */
    List<BuiltInCheck> all() {
        return List.of(
            new BuriedVerb(),
            new BareDemonstrative(),
            new ParagraphDemonstrative()
        );
    }
}
