package eu.ciechanowiec.adocent.document.wording;

import eu.ciechanowiec.adocent.facts.ParagraphLocation;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;

/**
 * The author-written wording that one stretch of a document covers.
 *
 * <p>A rule about words matches a line at a time, but a rule that measures prose measures a sentence
 * or a paragraph, and those are elements of the model rather than lines of the sources. Both read the
 * same masked view, so the reading of a span out of that view lives beside the walk over its lines
 * rather than in the group that first needed it.
 *
 * <p>The masked view is line for line and column for column the sources it masks, which is what lets
 * a span be read off it by the line and column numbers the element carries. The reading of the
 * masked view is prepared once and read from for every span, because a rule that measures prose
 * asks for every sentence of the document.
 *
 * @param masked the reading of the sources with everything that is not author-written wording
 *               blanked out
 */
public record WordedSpan(SpanText masked) {

    /**
     * Reads the wording of one document.
     *
     * @param parsed the parsed document to read the wording of, with its native facts
     * @return the reading, ready to give the wording of any span of that document
     */
    public static WordedSpan of(ParsedDocument parsed) {
        return new WordedSpan(new SpanText(new AuthorWording(parsed).masked()));
    }

    /**
     * Reads the wording of one document with the author's own quotations kept in it.
     *
     * @param parsed the parsed document to read the wording of, with its native facts
     * @return the reading, ready to give the wording of any span of that document
     */
    public static WordedSpan quoting(ParsedDocument parsed) {
        return new WordedSpan(new SpanText(new AuthorWording(parsed).maskedWithQuotations()));
    }

    /**
     * Reads the wording of one document with every quotation in AsciiDoc quotation marks left out.
     *
     * @param parsed the parsed document to read the wording of, with its native facts
     * @return the reading, ready to give the wording of any span of that document
     */
    public static WordedSpan withoutQuotations(ParsedDocument parsed) {
        return new WordedSpan(new SpanText(new AuthorWording(parsed).maskedWithoutQuotations()));
    }

    /**
     * Reads wording only from this occurrence of a native paragraph.
     *
     * @param location the paragraph's complete native source extent
     * @return the same wording restricted to that occurrence
     */
    public WordedSpan within(ParagraphLocation location) {
        return new WordedSpan(this.masked().within(location.position(), location.lineCount()));
    }

    /**
     * Gives the wording written inside one span.
     *
     * @param span the place in the sources to read
     * @return the author-written wording of that place, with everything else blanked out
     */
    public String wording(SourceSpan span) {
        return this.masked().of(span);
    }
}
