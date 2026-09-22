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
        "Single-character ellipsis '%s' where the three periods this document writes every ellipsis "
            + "with are due"
    );

    /**
     * Reads characters without any declared vocabulary names.
     */
    NoUnicodeEllipsis() {
        this(new Vocabulary(Set.of()));
    }

    @Override
    public RuleId id() {
        return MarkupReading.rule("NoUnicodeEllipsis");
    }

    @Override
    public List<Finding> findings(Document document) {
        return ELLIPSIS.found(document, this.vocabulary());
    }
}
