package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * The structure rules about lists, the paragraphs around them, and the blocks attached to them.
 */
record ListChecks() {

    /**
     * Gives every rule of the group.
     *
     * @return the rules, each ready to read a document
     */
    List<BuiltInCheck> all() {
        return List.of(
            new NumberedParagraphs(),
            new NumberingDepth(),
            new LoneListItem(),
            new OrphanContinuation(),
            new GluedListItem(),
            new ContinuationContent()
        );
    }
}
