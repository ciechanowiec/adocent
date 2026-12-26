package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;

/**
 * Every markup rule about an anchor or a reference to one.
 *
 * <p>The batch exists so that no one type has to name every markup rule.
 *
 * @param vocabulary the effective document vocabulary
 */
public record AnchorChecks(Vocabulary vocabulary) {

    /**
     * Gives every rule of the batch.
     *
     * @return the rules, each ready to read a document
     */
    public List<BuiltInCheck> all() {
        return List.of(
            new ExplicitAnchors(),
            new AnchorFormat(),
            new AnchorInCodeSpan(),
            new XrefTargets(),
            new InternalReferences(),
            new SelfReference(),
            new AnchorReferenceText(),
            new SectionReferenceQualifier(),
            new ReferenceLocality(),
            new DefinitionUse(this.vocabulary())
        );
    }
}
