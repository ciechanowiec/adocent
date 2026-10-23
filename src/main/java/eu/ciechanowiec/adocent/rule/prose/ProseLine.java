package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.document.FormattingMarks;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * One source line, read as a prose rule reads it.
 *
 * <p>The wording is the line with everything that is not body prose blanked out, character for
 * character as long as the line it masks. A rule may therefore match against the wording and report
 * what it matched at the column the line was really written at.
 *
 * <p>A match is reported without the whitespace around it. Several of the patterns take a space
 * before or after the wording they are about, because that is how they tell a word from the middle
 * of a longer one, and the space is never the defect.
 *
 * <p>A rule may report a group of its match rather than the whole of it. A pattern that has to read
 * the words around the defect to recognize it, such as the one about a series missing its final
 * comma, would otherwise underline the whole series instead of the place the comma is due.
 *
 * <p>A quotation the author writes in AsciiDoc quotation marks is blanked from the wording, as a
 * monospaced span is, yet the words inside it are the author's own unless a source the document
 * cites holds them. The line therefore carries a second reading in which those words stand, for the
 * rules that judge a word or a phrase wherever the author wrote it.
 *
 * @param written the line as the document writes it
 * @param wording the body prose of the line, with everything else blanked out
 * @param quoting the body prose of the line with the author's own quotations kept as well
 */
record ProseLine(SourceLine written, String wording, String quoting) {

    /*
     * Group zero of a match is the whole of it, which is what a rule reports when it names no group.
     */
    private static final int WHOLE = 0;

    /*
     * An AsciiDoc quotation in double or single curved quotes, a straight double quotation, and a
     * quotation in typographic marks as English and Polish print them.
     */
    private static final Pattern QUOTED = Pattern.compile(
        "\"`[^\\n]*?`\"|'`[^\\n]*?`'|\"[^\"\\n]*\"|\\u201E[^\\u201D\\n]*\\u201D|\\u201C[^\\u201D\\n]*\\u201D"
    );

    /**
     * Reads a line whose quotations, if it has any, are all blanked from its wording.
     *
     * @param written the line as the document writes it
     * @param wording the body prose of the line, with everything else blanked out
     */
    ProseLine(SourceLine written, String wording) {
        this(written, wording, wording);
    }

    /**
     * Gives the wording with the delimiters of every valid italic, bold and highlighted span blanked.
     *
     * <p>A corpus tells a word from the middle of an identifier by an underscore beside it, yet the
     * underscore that opens or closes italics is markup rather than part of the word it touches, and
     * so are the asterisks of bold and the hashes of highlight. Blanking those delimiters keeps every
     * column, so emphasis gives a phrase no exemption, while an escaped, unmatched or inner mark
     * still joins the word it stands in.
     *
     * @return the wording, with each valid delimiter of emphasis read as a space
     */
    String unmarked() {
        return FormattingMarks.unemphasized(this.wording());
    }

    /**
     * Gives this line as read with the author's own quotations kept in its wording.
     *
     * @return the line whose wording is the quoting reading
     */
    ProseLine quotations() {
        return new ProseLine(this.written(), this.quoting(), this.quoting());
    }

    /**
     * Gives the wording one match covers, without the whitespace around it.
     *
     * @param match the match to read
     * @return the matched wording, stripped
     */
    String matched(MatchResult match) {
        return this.matched(match, WHOLE);
    }

    /**
     * Gives the wording one group of a match covers, without the whitespace around it.
     *
     * @param match the match to read
     * @param group the group of the match to read
     * @return the matched wording, stripped
     */
    String matched(MatchResult match, int group) {
        return this.wording().substring(match.start(group), match.end(group)).strip();
    }

    /**
     * Tells whether a match covers wording the author wrote unbroken.
     *
     * <p>Blanking keeps the columns of what it masks, so a stretch of markup inside a match reads as
     * a run of spaces and is indistinguishable from the spaces the author typed. A rule about words
     * standing next to each other has to tell the two apart, because two words the author separated
     * by markup were never standing next to each other. Comparing the match against the line as
     * written answers it: they agree only where the mask took nothing away.
     *
     * @param match the match to read
     * @return whether the mask blanked nothing inside the match
     */
    boolean unbroken(MatchResult match) {
        return this.wording()
            .substring(match.start(), match.end())
            .contentEquals(this.written().text().substring(match.start(), match.end()));
    }

    /**
     * Tells whether a match stands inside a quotation the line writes.
     *
     * <p>A word inside a quotation is the wording of someone else, which the author of the document
     * cannot repair there.
     *
     * @param match the match to read
     * @return whether a quotation of the line as written encloses the match
     */
    boolean quoted(MatchResult match) {
        return QUOTED.matcher(this.written().text()).results()
            .anyMatch(quotation -> quotation.start() < match.start() && match.end() < quotation.end());
    }

    /**
     * Raises a finding about one match on this line.
     *
     * @param match   the match the rule objects to
     * @param message what the rule objects to
     * @return the finding, placed at the columns the match covers
     */
    Finding found(MatchResult match, String message) {
        return this.found(match, WHOLE, message);
    }

    /**
     * Raises a finding about one group of a match on this line.
     *
     * @param match   the match the rule objects to
     * @param group   the group of the match the finding is placed at
     * @param message what the rule objects to
     * @return the finding, placed at the columns the group covers
     */
    Finding found(MatchResult match, int group, String message) {
        return new Finding(
            this.span(match.start(group), match.end(group)), message, Optional.empty()
        );
    }

    private SourceSpan span(int from, int until) {
        int start = this.start(from, until);
        return new SourceSpan(
            this.written().path(),
            this.written().number(),
            start + 1,
            this.written().number(),
            Math.max(start + 1, this.end(from, until))
        );
    }

    private int start(int from, int until) {
        int scanned = from;
        while (scanned < until && Character.isWhitespace(this.wording().charAt(scanned))) {
            scanned += 1;
        }
        return scanned == until ? from : scanned;
    }

    private int end(int from, int until) {
        int scanned = until;
        while (scanned > from && Character.isWhitespace(this.wording().charAt(scanned - 1))) {
            scanned -= 1;
        }
        return scanned;
    }
}
