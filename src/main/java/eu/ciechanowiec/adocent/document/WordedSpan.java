package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.SourceSpan;

/**
 * The author-written wording that one stretch of a document covers.
 *
 * <p>A rule about words matches a line at a time, but a rule that measures prose measures a sentence
 * or a paragraph, and those are elements of the model rather than lines of the sources. Both read the
 * same masked view, so the reading of a span out of that view lives beside the walk over its lines
 * rather than in the group that first needed it.
 *
 * <p>The masked view is line for line and column for column the sources it masks, which is what lets
 * a span be read off it by the line and column numbers the element carries.
 *
 * @param masked the sources with everything that is not author-written wording blanked out
 */
public record WordedSpan(DocumentSource masked) {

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
        return new SpanText(this.masked()).of(span);
    }
}
