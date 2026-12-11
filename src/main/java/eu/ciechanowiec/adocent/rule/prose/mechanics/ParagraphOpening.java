package eu.ciechanowiec.adocent.rule.prose.mechanics;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseAddress;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseLine;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The capitalized word a paragraph of body prose opens with, read on the line the paragraph opens on.
 *
 * <p>The rules that judge how a paragraph opens read the same place: the first letter of the
 * paragraph, written with a capital after nothing but whitespace, emphasis marks and inline anchors.
 * A quotation, a code span or a parenthesis before the letter makes the word part of what follows
 * them, and a lowercase letter is what a genuine-list item opens with, so neither opens a paragraph
 * that such a rule reads.
 *
 * @param line  the line the paragraph opens on
 * @param start the index of the opening letter in the wording of the line
 */
record ParagraphOpening(ProseLine line, int start) {

    /*
     * What may stand before the opening word on its line without being read: whitespace, the marks of
     * emphasis and highlight, and an inline anchor.
     */
    private static final Pattern MARKUP = Pattern.compile("\\[\\[[^]]*]]|\\[#[^]]*]|[\\s*_#]");

    private static final Pattern LETTER = Pattern.compile("\\p{L}");

    /**
     * Indexes the prose lines of a document by the place each is written at.
     *
     * @param lines the prose lines of the document
     * @return each line under its path and line number
     */
    static Map<ProseAddress, ProseLine> indexed(List<ProseLine> lines) {
        return lines.stream()
            .collect(
                Collectors.toMap(
                    line -> new ProseAddress(line.written().path(), line.written().number()),
                    Function.identity(),
                    (first, _) -> first
                )
            );
    }

    /**
     * Reads the capitalized opening of a paragraph.
     *
     * <p>A paragraph whose first line holds no wording opens with something a reader does not read as
     * a word, such as a code span, and has no opening.
     *
     * @param paragraph the paragraph
     * @param lines     the prose lines of the document, indexed by place
     * @return the opening, when the paragraph opens with a capitalized word
     */
    static Optional<ParagraphOpening> of(Paragraph paragraph, Map<ProseAddress, ProseLine> lines) {
        SourceSpan span = paragraph.span();
        return Optional.ofNullable(lines.get(new ProseAddress(span.path(), span.startLine())))
            .flatMap(line -> capitalized(line, span.startColumn() - 1));
    }

    /**
     * Matches an expression at the opening letter.
     *
     * @param expression the expression the opening is to begin with
     * @return the match, when the paragraph opens with it
     */
    Optional<MatchResult> matched(Pattern expression) {
        String wording = this.line().wording();
        Matcher matcher = expression.matcher(wording).region(this.start(), wording.length());
        return matcher.lookingAt() ? Optional.of(matcher.toMatchResult()) : Optional.empty();
    }

    /**
     * Reports a match of the opening, naming what was matched in the message.
     *
     * @param match   the match of the opening
     * @param message the message, which carries one {@code %s} for the matched wording
     * @return the finding
     */
    Finding found(MatchResult match, String message) {
        return this.line().found(match, message.formatted(this.line().matched(match)));
    }

    private static Optional<ParagraphOpening> capitalized(ProseLine line, int from) {
        String wording = line.wording();
        Matcher letter = LETTER.matcher(wording);
        if (from < 0 || from >= wording.length() || !letter.find(from)) {
            return Optional.empty();
        }
        int start = letter.start();
        String before = line.written().text().substring(from, Math.min(start, line.written().text().length()));
        boolean opens = MARKUP.matcher(before).replaceAll("").isEmpty()
            && Character.isUpperCase(wording.codePointAt(start));
        return opens ? Optional.of(new ParagraphOpening(line, start)) : Optional.empty();
    }
}
