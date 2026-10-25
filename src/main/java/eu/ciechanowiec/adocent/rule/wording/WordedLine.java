package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import java.util.Optional;
import java.util.regex.MatchResult;

/**
 * One source line, read as only the wording its author wrote for a reader.
 *
 * <p>The line arrives already masked, so every character a reader never reads as wording stands as a
 * space and every character that survives stands at the column it was written at. A rule may
 * therefore match against the text of the line and report what it matched where the document really
 * wrote it.
 *
 * @param masked the line with everything that is not author-written wording blanked out
 */
public record WordedLine(SourceLine masked) {

    /**
     * Gives the wording of the line.
     *
     * @return the masked text of the line
     */
    public String wording() {
        return this.masked().text();
    }

    /**
     * Gives the wording one match covers.
     *
     * @param match the match to read
     * @return the matched wording
     */
    public String matched(MatchResult match) {
        return this.wording().substring(match.start(), match.end());
    }

    /**
     * Raises a finding about one match on this line.
     *
     * @param match   the match the rule objects to
     * @param message what the rule objects to
     * @return the finding, placed at the columns the match covers
     */
    public Finding found(MatchResult match, String message) {
        return new Finding(this.span(match), message, Optional.empty());
    }

    /**
     * Raises a finding about one match on this line, naming the wording that repairs it.
     *
     * @param match       the match the rule objects to
     * @param message     what the rule objects to
     * @param replacement the wording that would satisfy the rule
     * @return the finding, placed at the columns the match covers
     */
    public Finding found(MatchResult match, String message, String replacement) {
        return new Finding(this.span(match), message, Optional.of(replacement));
    }

    private SourceSpan span(MatchResult match) {
        int start = match.start() + 1;
        return new SourceSpan(
            this.masked().path(),
            this.masked().number(),
            start,
            this.masked().number(),
            Math.max(start, match.end())
        );
    }
}
