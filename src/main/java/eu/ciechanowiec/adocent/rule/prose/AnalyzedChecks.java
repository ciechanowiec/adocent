package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * The batch of prose rules that read a sentence through a model rather than through a pattern.
 *
 * <p>Three of the rules read the parts of speech the grammar engine gives the words of a sentence,
 * and one reads the direction the embedding model gives the whole sentence. They stand apart from
 * the pattern rules of the other batches because what they read is not written in the sentence but
 * inferred from it, which is also what makes them the four rules of the forty that need a model at
 * hand.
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
            new ParagraphDemonstrative(),
            new Restatement()
        );
    }
}
