package eu.ciechanowiec.adocent.rule.prose.corpus;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseLine;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseReading;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * A corpus of wording no body prose may carry, with what a rule says about wording it found.
 *
 * <p>Most rules of the group are exactly this: an expression and a sentence. Keeping the walk in one
 * place is what lets each of those rules be its corpus, its message and nothing else, and what makes
 * every one of them report a match the same way, at the columns the wording was written at.
 *
 * @param pattern the expression matching the wording the rule objects to
 * @param message what the rule says, with the wording it found filled into it
 * @param about   which of the matches of the expression the rule objects to
 */
public record TokenSweep(Pattern pattern, String message, BiPredicate<ProseLine, MatchResult> about) {

    /**
     * A corpus whose every match is a defect.
     *
     * @param pattern the expression matching the wording the rule objects to
     * @param message what the rule says, with the wording it found filled into it
     */
    public TokenSweep(Pattern pattern, String message) {
        this(pattern, message, (_, _) -> true);
    }

    /**
     * Finds every stretch of body prose the corpus objects to.
     *
     * @param parsed the document to read
     * @return one finding for each match, at the columns the match covers
     */
    public List<Finding> found(ParsedDocument parsed) {
        return new ProseReading(parsed).lines().stream().flatMap(this::on).toList();
    }

    /**
     * Finds every stretch of body prose the corpus objects to, the author's own quotations included.
     *
     * @param parsed the document to read
     * @return one finding for each match, at the columns the match covers
     */
    List<Finding> foundWithQuotations(ParsedDocument parsed) {
        return new ProseReading(parsed).quotingLines().stream().flatMap(this::on).toList();
    }

    /**
     * Finds every stretch of body prose and of ordinary footnotes the corpus objects to.
     *
     * @param parsed the document to read
     * @return one finding for each match, at the columns the match covers
     */
    public List<Finding> foundWithNotes(ParsedDocument parsed) {
        ProseReading reading = new ProseReading(parsed);
        return Stream.concat(reading.lines().stream(), reading.noteLines().stream()).flatMap(this::on).toList();
    }

    /**
     * Finds every stretch of body prose and of ordinary footnotes the corpus objects to, the author's
     * own quotations included.
     *
     * @param parsed the document to read
     * @return one finding for each match, at the columns the match covers
     */
    public List<Finding> foundWithQuotationsAndNotes(ParsedDocument parsed) {
        ProseReading reading = new ProseReading(parsed);
        return Stream.concat(reading.quotingLines().stream(), reading.noteLines().stream().map(ProseLine::quotations))
            .flatMap(this::on).toList();
    }

    private Stream<Finding> on(ProseLine line) {
        return this.pattern()
            .matcher(line.unmarked())
            .results()
            .filter(match -> this.about().test(line, match))
            .map(match -> line.found(match, this.message().formatted(line.matched(match))));
    }
}
