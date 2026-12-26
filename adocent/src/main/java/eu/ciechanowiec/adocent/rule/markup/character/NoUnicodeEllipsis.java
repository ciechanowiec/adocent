package eu.ciechanowiec.adocent.rule.markup.character;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.MarkupCharacterMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.Map;

/**
 * Rejects the single-character ellipsis.
 *
 * <p>The one-character ellipsis is indistinguishable on the page from three periods and quite
 * distinguishable to everything else: a search for three periods misses it, a fixed-width diagram
 * built around it loses a column, and a terminal that cannot render it prints a box. Three periods
 * say the same thing everywhere.
 *
 * @param vocabulary the exact declared names whose characters are preserved
 */
record NoUnicodeEllipsis(Vocabulary vocabulary) implements BuiltInCheck {

    /*
     * The one-character ellipsis, named by code point because a source file here carries no
     * character outside ASCII and writes no escape for one either.
     */
    private static final int POINT = 0x2026;

    private static final BannedCharacters ELLIPSIS = new BannedCharacters(
        Map.of(Character.toString(POINT), "..."),
        MarkupCharacterMessage.ELLIPSIS
    );

    @Override
    public RuleId id() {
        return MarkupReading.rule("NoUnicodeEllipsis");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return ELLIPSIS.found(parsed, this.vocabulary());
    }
}
