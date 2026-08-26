package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.api.SourceSpan;
import eu.ciechanowiec.adocent.document.AuthorWording;
import java.util.stream.Collectors;

/**
 * The author-written wording that one stretch of a document covers.
 *
 * <p>A rule about words matches a line at a time, but a rule that measures prose measures a sentence
 * or a paragraph, and those are elements of the model rather than lines of the sources. Both read the
 * same masked view, so the reading of a span out of that view lives beside the walk over its lines
 * rather than in the group that first needed it.
 *
 * <p>The masked view is line for line and column for column the sources it masks, which is what lets
 * a span be read off it by the line and column numbers the element carries. The lines a span covers
 * are joined by single spaces, because a sentence written over several lines is one sentence and its
 * line breaks separate words rather than belonging to any of them.
 *
 * @param masked the sources with everything that is not author-written wording blanked out
 */
public record WordedSpan(DocumentSource masked) {

    private static final String BREAK = " ";

    /**
     * Reads the wording of one document.
     *
     * @param document the parsed document to read the wording of
     * @return the reading, ready to give the wording of any span of that document
     */
    public static WordedSpan of(Document document) {
        return new WordedSpan(new AuthorWording(document.source()).masked());
    }

    /**
     * Gives the wording written inside one span.
     *
     * @param span the place in the sources to read
     * @return the author-written wording of that place, with everything else blanked out
     */
    public String wording(SourceSpan span) {
        return this.masked()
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
