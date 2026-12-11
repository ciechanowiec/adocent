package eu.ciechanowiec.adocent.rule.structure.list;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;

/**
 * The structure rules about lists, the paragraphs around them, and the blocks attached to them.
 *
 * @param vocabulary the spellings whose capitalization belongs to the document
 */
public record ListChecks(Vocabulary vocabulary) {

    /**
     * Gives every rule of the group.
     *
     * @return the rules, each ready to read a document
     */
    public List<BuiltInCheck> all() {
        return List.of(
            new NumberedParagraphs(),
            new NumberedProseIntroduction(this.vocabulary()),
            new NumberingDepth(),
            new GenuineList(this.vocabulary()),
            new LoneListItem(),
            new TableHeaders(),
            new OrphanContinuation(),
            new GluedListItem(),
            new InlineLabel(),
            new ContinuationContent()
        );
    }
}
