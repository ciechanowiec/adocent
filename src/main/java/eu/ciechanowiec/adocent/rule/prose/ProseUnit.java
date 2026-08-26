package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.api.SourceSpan;
import java.util.Optional;
import java.util.regex.MatchResult;

/**
 * One stretch of body prose, read from where its wording starts.
 *
 * <p>A rule about how a piece of prose opens cannot read lines, because the first line of a
 * paragraph written in a list item or as an inline admonition starts part of the way in and what
 * stands before it is a marker rather than a word. The parse already knows where the wording starts,
 * so a unit carries that column and the wording that follows it.
 *
 * @param written the line the stretch of prose starts on
 * @param column  the one-based column of that line the wording starts at
 * @param wording the wording of the stretch on that line, from that column onwards
 */
record ProseUnit(SourceLine written, int column, String wording) {

    /**
     * Raises a finding about one match on the opening line of this stretch of prose.
     *
     * @param match   the match the rule objects to
     * @param message what the rule objects to
     * @return the finding, placed at the columns the match covers
     */
    Finding found(MatchResult match, String message) {
        int start = this.column() + match.start();
        return new Finding(
            new SourceSpan(
                this.written().path(),
                this.written().number(),
                start,
                this.written().number(),
                Math.max(start, this.column() + match.end() - 1)
            ),
            message,
            Optional.empty()
        );
    }
}
