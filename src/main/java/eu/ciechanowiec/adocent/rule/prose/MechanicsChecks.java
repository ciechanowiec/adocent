package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Every prose rule about the punctuation and the shape of a sentence.
 *
 * <p>The batch exists so that no one type has to name thirty-six rules.
 */
record MechanicsChecks() {

    /**
     * Gives every rule of the batch.
     *
     * @return the rules, each ready to read a document
     */
    List<BuiltInCheck> all() {
        return List.of(
            new Semicolons(),
            new ColonCase(),
            new OxfordComma(),
            new SentenceOpener(),
            new ParagraphBut(),
            new Repetition(),
            new Annotations(),
            new LyHyphens()
        );
    }
}
