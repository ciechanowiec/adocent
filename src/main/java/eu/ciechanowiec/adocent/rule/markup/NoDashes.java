package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Rejects en and em dashes, Unicode hyphens and nonbreaking hyphens.
 *
 * <p>Both are typed as a hyphen and both render as one, so the document writes one dash character
 * and every author reaches it from the keyboard they already have. A dash pasted in from a word
 * processor also survives a round trip through a terminal, a diff and a patch far less reliably than
 * the hyphen it was meant to be.
 *
 * @param vocabulary the exact declared names whose characters are preserved
 */
record NoDashes(Vocabulary vocabulary) implements BuiltInCheck {

    /*
     * The em dash and the en dash, named by code point because a source file here carries no
     * character outside ASCII and writes no escape for one either.
     */
    private static final int EM = 0x2014;

    private static final int EN = 0x2013;

    private static final int UNICODE_HYPHEN = 0x2010;

    private static final int NONBREAKING_HYPHEN = 0x2011;

    private static final String HYPHEN = "-";

    private static final BannedCharacters DASHES = new BannedCharacters(
        Map.of(
            Character.toString(EM), HYPHEN, Character.toString(EN), HYPHEN,
            Character.toString(UNICODE_HYPHEN), HYPHEN, Character.toString(NONBREAKING_HYPHEN), HYPHEN
        ),
        "Dash '%s' where the hyphen this document writes every dash with is due"
    );

    /**
     * Reads characters without any declared vocabulary names.
     */
    NoDashes() {
        this(new Vocabulary(Set.of()));
    }

    @Override
    public RuleId id() {
        return MarkupReading.rule("NoDashes");
    }

    @Override
    public List<Finding> findings(Document document) {
        return DASHES.found(document, this.vocabulary());
    }
}
