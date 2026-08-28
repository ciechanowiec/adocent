package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.api.SourceSpan;
import java.util.stream.Collectors;

/**
 * The text one stretch of a document covers, read off the sources by line and column.
 *
 * <p>A span names lines and columns, so reading it back needs nothing but sources laid out in those
 * same lines and columns. The reading is therefore given the sources rather than finding them, which
 * is what lets one span be read twice over: once off the sources as written, and once off the
 * author-written wording view of {@link AuthorWording}, whose blanking keeps every line and column of
 * what it masks. The two readings are the same length character for character, so an offset into the
 * one addresses the same place as that offset into the other.
 *
 * <p>The lines a span covers are joined by single spaces, because an element written over several
 * lines is one element and its line breaks separate words rather than belonging to any of them.
 *
 * @param source the sources to read the stretch off
 */
public record SpanText(DocumentSource source) {

    private static final String BREAK = " ";

    /**
     * Gives the text written inside one span.
     *
     * @param span the place in the sources to read
     * @return the text of that place, with its line breaks folded to single spaces
     */
    public String of(SourceSpan span) {
        return this.source()
            .lines()
            .stream()
            .filter(line -> line.path().equals(span.path()))
            .filter(line -> line.number() >= span.startLine() && line.number() <= span.endLine())
            .map(line -> covered(line, span))
            .collect(Collectors.joining(BREAK));
    }

    /*
     * A line in the middle of a span is covered whole, while the first and the last line of it are
     * covered from the column the span opens at and up to the column it closes at. The columns are
     * held inside the line rather than trusted, because a span may close at the column a line would
     * have ended at had its last characters not been masked away.
     */
    private static String covered(SourceLine line, SourceSpan span) {
        String text = line.text();
        int from = line.number() == span.startLine()
            ? Math.min(span.startColumn() - 1, text.length())
            : 0;
        int upTo = line.number() == span.endLine()
            ? Math.min(span.endColumn(), text.length())
            : text.length();
        return from >= upTo ? "" : text.substring(from, upTo);
    }
}
