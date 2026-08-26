package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.BlockKind;
import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.DocumentElement;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Rejects a listing block that declares no language.
 *
 * <p>The language tag is what turns a wall of characters into highlighted code, and it also tells a
 * later reader what they are looking at when the block holds something they do not recognize. A
 * listing that holds no code at all is a literal block rather than a listing, so the missing tag is
 * either a missing tag or a block written as the wrong kind, and both are worth saying out loud.
 */
record LanguageTaggedListing() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return MarkupReading.rule("LanguageTaggedListing");
    }

    @Override
    public List<Finding> findings(Document document) {
        return document.body()
            .blocks()
            .stream()
            .filter(block -> block.kind() == BlockKind.LISTING)
            .filter(block -> block.languageTag().isEmpty())
            .map(LanguageTaggedListing::finding)
            .toList();
    }

    private static Finding finding(DocumentElement block) {
        return Finding.at(
            block,
            "Listing block declares no language, so it is neither highlighted nor labelled with "
                + "what a later reader is looking at"
        );
    }
}
