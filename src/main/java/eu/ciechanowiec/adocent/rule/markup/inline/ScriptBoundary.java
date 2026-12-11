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
 * Rejects a numeric superscript or subscript that runs a number into the next word.
 *
 * <p>Raised or lowered digits written after a number belong to that number, as the minutes of
 * {@code 21^00^} or the exponent of {@code 10^6^} do. A letter written directly after the closing
 * mark joins the word that follows to the number, so {@code godzinie 21^00^w dwóch} renders the
 * raised minutes and the word "w" as one, and the space after the number is missing.
 *
 * <p>Only digits between the marks, after a digit, are read. A formula such as {@code H~2~O} or
 * {@code CO~2~e}, a unit such as {@code m^2^}, an ordinal such as {@code 2^nd^}, a footnote number
 * after a word, and a number followed by a space or punctuation stay unreported. Code and verbatim
 * blocks are not wording, so they stay unreported too.
 */
record ScriptBoundary() implements BuiltInCheck {

    private static final Pattern SCRIPT = Pattern.compile("(?<=\\p{Nd})(?<!\\\\)([\\^~])\\p{Nd}+\\1(?=\\p{L})");

    @Override
    public RuleId id() {
        return MarkupReading.rule("ScriptBoundary");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        DocumentSource masked = new AuthorWording(parsed).masked();
        String message = WordingCatalog.carried().text(MarkupCodeMessage.JOINED_SCRIPT, parsed.document().language());
        return IntStream.rangeClosed(1, masked.count())
            .boxed()
            .flatMap(number -> on(masked.at(number), message))
            .toList();
    }

    private static Stream<Finding> on(SourceLine line, String message) {
        return SCRIPT.matcher(line.text()).results().map(
            script -> new Finding(
                new SourceSpan(line.path(), line.number(), script.start() + 1, line.number(), script.end()),
                message,
                Optional.empty()
            )
        );
    }
}
