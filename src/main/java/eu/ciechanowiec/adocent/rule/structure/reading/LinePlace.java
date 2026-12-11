package eu.ciechanowiec.adocent.rule.structure.reading;

import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import java.nio.file.Path;

/**
 * One line of the sources named by where it was written rather than by what it says.
 *
 * <p>An included file contributes lines whose numbers begin again at one, so a line number alone
 * names as many lines as the document reads files. The file and the number together name one line,
 * which is what lets a reading of the parsed model be matched against a reading of the sources.
 *
 * @param path   the file the line was written in, relative to the project repository root
 * @param number the one-based number of the line in that file
 */
public record LinePlace(Path path, int number) {

    /**
     * Names the place one source line was written at.
     *
     * @param line the line to name
     * @return the place of that line
     */
    public static LinePlace of(SourceLine line) {
        return new LinePlace(line.path(), line.number());
    }

    /**
     * Names the place the first line of one span was written at.
     *
     * @param span the span to name the first line of
     * @return the place of that line
     */
    public static LinePlace opening(SourceSpan span) {
        return new LinePlace(span.path(), span.startLine());
    }
}
