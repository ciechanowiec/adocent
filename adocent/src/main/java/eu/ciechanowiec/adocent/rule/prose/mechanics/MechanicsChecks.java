package eu.ciechanowiec.adocent.rule.prose.mechanics;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;

/**
 * Every prose rule about the punctuation and the shape of a sentence.
 *
 * <p>The batch exists so that no one type has to name every prose rule.
 *
 * @param vocabulary the vocabulary the document declares its own terms in
 */
public record MechanicsChecks(Vocabulary vocabulary) {

    /**
     * Gives every rule of the batch.
     *
     * @return the rules, each ready to read a document
     */
    public List<BuiltInCheck> all() {
        return List.of(
            new Semicolons(this.vocabulary()),
            new ParentheticalInformation(),
            new ColonCase(this.vocabulary()),
            new OxfordComma(),
            new ConjunctionOpening(),
            new ReferenceOpening(),
            new Repetition(),
            new Annotations(),
            new LyHyphens()
        );
    }
}
