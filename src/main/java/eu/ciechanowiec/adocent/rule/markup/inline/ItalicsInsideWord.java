package eu.ciechanowiec.adocent.rule.markup.inline;

import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.message.MarkupCodeMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Rejects unconstrained italics that open in the middle of a word.
 *
 * <p>A doubled underscore opens italics wherever it stands, so one written directly after a letter
 * slants the rest of the word and leaves its first letters upright: {@code p__o ukończeniu__}
 * renders as an upright "p" followed by a slanted "o ukończeniu". An author who writes the mark there
 * meant it before the word, or meant no italics at all.
 *
 * <p>Only the mark that opens a pair is read. A closing mark may stand directly before the macro or
 * the letter that follows the slanted words, as in a footnote attached to them or a symbol written
 * after a slanted variable, and the words it closes are whole.
 */
record ItalicsInsideWord() implements BuiltInCheck {

    private static final Pattern PAIR = Pattern.compile("(?<=[\\p{L}\\p{M}])(?<!\\\\)__(?=[^_\\s])(?:.+?)__");

    @Override
    public RuleId id() {
        return MarkupReading.rule("ItalicsInsideWord");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        DocumentSource masked = new AuthorWording(parsed).masked();
        String message = WordingCatalog.carried().text(
            MarkupCodeMessage.ITALICS_IN_WORD, parsed.document().language()
        );
        return IntStream.rangeClosed(1, masked.count())
            .boxed()
            .flatMap(number -> on(masked.at(number), message))
            .toList();
    }

    private static Stream<Finding> on(SourceLine line, String message) {
        return PAIR.matcher(line.text()).results().map(
            pair -> new Finding(
                new SourceSpan(line.path(), line.number(), pair.start() + 1, line.number(), pair.start() + 2),
                message,
                Optional.empty()
            )
        );
    }
}
