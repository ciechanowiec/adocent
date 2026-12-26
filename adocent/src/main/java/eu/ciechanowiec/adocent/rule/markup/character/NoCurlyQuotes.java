package eu.ciechanowiec.adocent.rule.markup.character;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.message.MarkupCharacterMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Rejects a curly quotation mark, whether typed or written in AsciiDoc notation.
 *
 * <p>A curly quote is direction-sensitive, so a quotation edited later ends up opening with the mark
 * that closes it, and nothing in the source shows that anything is wrong. The straight mark carries
 * no direction to get backwards, is typed from the keyboard, and is what the renderer curls for the
 * page anyway when curling is wanted.
 *
 * <p>The low single mark looks like a comma, and one written right after a word and before a space
 * stands where a comma is due, such as the last separator of a series. Such a mark is reported as the
 * mistyped comma it is rather than as a quotation mark to straighten. A low mark that opens a
 * quotation follows a space rather than a word.
 *
 * <p>AsciiDoc notation such as {@code "`word`"} or {@code patients`'} is read by {@link CurlyNotation},
 * because the renderer prints it as the curly mark this rule rejects when it is typed.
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

    private static final String COMMA = ",";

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
        MarkupCharacterMessage.CURLY_QUOTE
    );

    @Override
    public RuleId id() {
        return MarkupReading.rule("NoCurlyQuotes");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        DocumentSource source = parsed.document().source();
        Language language = parsed.document().language();
        return Stream.concat(
            QUOTES.found(parsed, this.vocabulary()).stream().map(finding -> comma(finding, source, language)),
            new CurlyNotation(this.vocabulary()).found(parsed).stream()
        ).toList();
    }

    private static Finding comma(Finding finding, DocumentSource source, Language language) {
        SourceSpan span = finding.span();
        int index = span.startColumn() - 1;
        boolean mistyped = index > 0 && source.written(span).filter(text -> mistyped(text, index)).isPresent();
        return mistyped
            ? new Finding(
                span,
                WordingCatalog.carried().formatted(
                    MarkupCharacterMessage.LOW_SINGLE_QUOTE, language, Character.toString(SINGLE_LOW)
                ),
                Optional.of(COMMA)
            )
            : finding;
    }

    private static boolean mistyped(String text, int index) {
        boolean spaced = index + 1 < text.length() && text.charAt(index + 1) == ' ';
        return spaced && text.codePointAt(index) == SINGLE_LOW && Character.isLetter(text.charAt(index - 1));
    }
}
