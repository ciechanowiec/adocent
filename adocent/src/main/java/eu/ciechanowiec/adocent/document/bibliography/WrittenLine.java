package eu.ciechanowiec.adocent.document.bibliography;

import eu.ciechanowiec.adocent.facts.SourceLine;
import java.util.regex.Pattern;

/**
 * One line judged on whether the document, rather than the AsciiDoc preprocessor, writes it.
 *
 * <p>A conditional directive turns a stretch of a document on or off for one backend, so it stands
 * around markup without being markup of its own and a reader is never shown it. The document ends
 * with such a stretch, the HTML footer, and the passthrough block inside it is already read as
 * verbatim, which leaves the two directives that guard the block as the only lines of the footer a
 * reader of the sources would otherwise take for the document's own writing.
 *
 * <p>The include directive is left out of this reading, because the sources every reader of a
 * document works on are expanded ones, in which no include directive survives.
 *
 * @param line the line to judge
 */
public record WrittenLine(SourceLine line) {

    private static final Pattern DIRECTIVE = Pattern.compile("^(?:ifdef|ifndef|ifeval|endif)::");

    /**
     * Says whether the document writes the line.
     *
     * @return whether the line is markup of the document rather than a conditional directive
     */
    public boolean written() {
        return !DIRECTIVE.matcher(this.line().text().strip()).find();
    }
}
