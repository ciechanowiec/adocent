package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.anchor.AnchorChecks;
import eu.ciechanowiec.adocent.rule.markup.block.BlockChecks;
import eu.ciechanowiec.adocent.rule.markup.character.CharacterChecks;
import eu.ciechanowiec.adocent.rule.markup.code.CodeMarkChecks;
import eu.ciechanowiec.adocent.rule.markup.footnote.FootnoteChecks;
import eu.ciechanowiec.adocent.rule.markup.inline.InlineChecks;
import eu.ciechanowiec.adocent.rule.markup.link.LinkChecks;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.stream.Stream;

/**
 * Every rule of the markup group.
 *
 * <p>The group is closed: the rules named here are the markup rules adocent has, and a run reads a
 * document with all of them or with the subset the configuration leaves enabled. They are assembled
 * in seven batches, one for anchors and references, one for footnotes, one for inline marks, one for
 * marks inside or around code, one for links and images, one for whole blocks, and one for banned
 * characters, so that no one type has to name the whole group. No markup rule reads a numeric
 * setting, so none of them is given the configuration to read one from.
 *
 * @param vocabulary the names whose spelling and case the document declares
 */
public record MarkupChecks(Vocabulary vocabulary) {

    /**
     * Gives every rule of the group.
     *
     * @return the rules, each ready to read a document
     */
    public List<BuiltInCheck> all() {
        return Stream.of(
            new AnchorChecks(this.vocabulary()).all(),
            FootnoteChecks.all(),
            new InlineChecks(this.vocabulary()).all(),
            CodeMarkChecks.all(),
            LinkChecks.all(),
            BlockChecks.all(),
            new CharacterChecks(this.vocabulary()).all()
        ).flatMap(List::stream)
            .toList();
    }
}
