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
import java.util.stream.Stream;

/**
 * Rejects dash characters and double hyphens that render as em dashes in authored prose.
 *
 * <p>Each of them is typed as a hyphen and renders as one, so the document writes one dash character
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

    /*
     * The figure dash and the minus sign look like a hyphen or an en dash, so a writer can't tell
     * from the source which of them a range or a negative number carries.
     */
    private static final int FIGURE_DASH = 0x2012;

    private static final int MINUS = 0x2212;

    private static final String HYPHEN = "-";

    private static final BannedCharacters DASHES = new BannedCharacters(
        Map.of(
            Character.toString(EM), HYPHEN, Character.toString(EN), HYPHEN,
            Character.toString(UNICODE_HYPHEN), HYPHEN, Character.toString(NONBREAKING_HYPHEN), HYPHEN,
            Character.toString(FIGURE_DASH), HYPHEN, Character.toString(MINUS), HYPHEN
        ),
        MarkupCharacterMessage.DASH
    );

    @Override
    public RuleId id() {
        return MarkupReading.rule("NoDashes");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return Stream.concat(
            DASHES.found(parsed, this.vocabulary()).stream(),
            new RenderedDashes(this.vocabulary()).found(parsed).stream()
        ).toList();
    }
}
