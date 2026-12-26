package eu.ciechanowiec.adocent.facts;

import java.nio.file.Path;

/**
 * One line of AsciiDoc exactly as its author wrote it, together with where it was written.
 *
 * <p>Expanding an include directive replaces one line of the including file with every line of the
 * included one, and each of those lines keeps naming the file and the line number it came from. That
 * is what makes the flattened source a faithful record of the sources rather than a copy of them.
 *
 * @param path   the file the line was written in, relative to the project repository root
 * @param number the one-based number of the line in that file
 * @param text   the text of the line, without its line terminator
 */
public record SourceLine(Path path, int number, String text) implements DocumentElement {

    /**
     * Gives the span covering the whole of this line.
     *
     * @return the span of the line, which is empty of columns when the line is empty
     */
    @Override
    public SourceSpan span() {
        return new SourceSpan(
            this.path(), this.number(), 1, this.number(), Math.max(1, this.text().length())
        );
    }
}
