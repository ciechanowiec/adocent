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
 * Rejects a curly quotation mark.
 *
 * <p>A curly quote is direction-sensitive, so a quotation edited later ends up opening with the mark
 * that closes it, and nothing in the source shows that anything is wrong. The straight mark carries
 * no direction to get backwards, is typed from the keyboard, and is what the renderer curls for the
 * page anyway when curling is wanted.
 *
 * @param vocabulary the exact declared names whose characters are preserved
 */
record NoCurlyQuotes(Vocabulary vocabulary) implements BuiltInCheck {

    /*
     * The supported typographic quotation marks, named by code point to keep this source plain.
     */
    private static final int LOW = 0x201E;

    private static final int LEFT = 0x201C;

    private static final int RIGHT = 0x201D;

    private static final int SINGLE_LOW = 0x201A;

    private static final int SINGLE_LEFT = 0x2018;

    private static final int SINGLE_RIGHT = 0x2019;

    private static final int SINGLE_REVERSED = 0x201B;

    private static final int DOUBLE_REVERSED = 0x201F;

    private static final int GUILLEMET_LEFT = 0x00AB;

    private static final int GUILLEMET_RIGHT = 0x00BB;

    private static final int GUILLEMET_SINGLE_LEFT = 0x2039;

    private static final int GUILLEMET_SINGLE_RIGHT = 0x203A;

    private static final String SINGLE = "'";

    private static final String STRAIGHT = "\"";

    private static final BannedCharacters QUOTES = new BannedCharacters(
        Map.ofEntries(
            Map.entry(Character.toString(LOW), STRAIGHT),
            Map.entry(Character.toString(LEFT), STRAIGHT),
            Map.entry(Character.toString(RIGHT), STRAIGHT),
            Map.entry(Character.toString(DOUBLE_REVERSED), STRAIGHT),
            Map.entry(Character.toString(SINGLE_LOW), SINGLE),
            Map.entry(Character.toString(SINGLE_LEFT), SINGLE),
            Map.entry(Character.toString(SINGLE_RIGHT), SINGLE),
            Map.entry(Character.toString(SINGLE_REVERSED), SINGLE),
            Map.entry(Character.toString(GUILLEMET_LEFT), STRAIGHT),
            Map.entry(Character.toString(GUILLEMET_RIGHT), STRAIGHT),
            Map.entry(Character.toString(GUILLEMET_SINGLE_LEFT), SINGLE),
            Map.entry(Character.toString(GUILLEMET_SINGLE_RIGHT), SINGLE)
        ),
        "Curly quotation mark '%s' where the straight mark this document writes every quotation "
            + "with is due"
    );

    /**
     * Reads characters without any declared vocabulary names.
     */
    NoCurlyQuotes() {
        this(new Vocabulary(Set.of()));
    }

    @Override
    public RuleId id() {
        return MarkupReading.rule("NoCurlyQuotes");
    }

    @Override
    public List<Finding> findings(Document document) {
        return QUOTES.found(document, this.vocabulary());
    }
}
