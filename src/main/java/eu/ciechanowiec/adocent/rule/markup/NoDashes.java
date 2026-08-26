package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Map;

/**
 * Rejects an em dash and an en dash.
 *
 * <p>Both are typed as a hyphen and both render as one, so the document writes one dash character
 * and every author reaches it from the keyboard they already have. A dash pasted in from a word
 * processor also survives a round trip through a terminal, a diff and a patch far less reliably than
 * the hyphen it was meant to be.
 */
record NoDashes() implements BuiltInCheck {

    /*
     * The em dash and the en dash, named by code point because a source file here carries no
     * character outside ASCII and writes no escape for one either.
     */
    private static final int EM = 0x2014;

    private static final int EN = 0x2013;

    private static final String HYPHEN = "-";

    private static final BannedCharacters DASHES = new BannedCharacters(
        Map.of(Character.toString(EM), HYPHEN, Character.toString(EN), HYPHEN),
        "Dash '%s' where the hyphen this document writes every dash with is due"
    );

    @Override
    public RuleId id() {
        return MarkupReading.rule("NoDashes");
    }

    @Override
    public List<Finding> findings(Document document) {
        return DASHES.found(document);
    }
}
