package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Map;

/**
 * Rejects a curly quotation mark.
 *
 * <p>A curly quote is direction-sensitive, so a quotation edited later ends up opening with the mark
 * that closes it, and nothing in the source shows that anything is wrong. The straight mark carries
 * no direction to get backwards, is typed from the keyboard, and is what the renderer curls for the
 * page anyway when curling is wanted.
 */
record NoCurlyQuotes() implements BuiltInCheck {

    /*
     * The three curly double quotation marks, named by code point because a source file here carries
     * no character outside ASCII and writes no escape for one either.
     */
    private static final int LOW = 0x201E;

    private static final int LEFT = 0x201C;

    private static final int RIGHT = 0x201D;

    private static final String STRAIGHT = "\"";

    private static final BannedCharacters QUOTES = new BannedCharacters(
        Map.of(
            Character.toString(LOW), STRAIGHT,
            Character.toString(LEFT), STRAIGHT,
            Character.toString(RIGHT), STRAIGHT
        ),
        "Curly quotation mark '%s' where the straight mark this document writes every quotation "
            + "with is due"
    );

    @Override
    public RuleId id() {
        return MarkupReading.rule("NoCurlyQuotes");
    }

    @Override
    public List<Finding> findings(Document document) {
        return QUOTES.found(document);
    }
}
