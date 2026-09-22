package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;

/**
 * Which conversion produces which format, over the one document a run converts.
 *
 * <p>Everything a converter needs is settled once, before any format is produced, so that the choice
 * of a converter is nothing but the choice. What the three converters share they share here rather
 * than each reading it for itself, and what only one of them needs it asks for at the moment it is
 * chosen.
 *
 * @param source    the document to convert, which names the directory a converter is called in
 * @param document  the parsed document a route that cannot read AsciiDoc is fed from
 * @param pandoc    the Pandoc executable a DOCX conversion calls
 * @param resources the themes, fonts and reference documents the run is styled by
 */
record Renderings(
    SourceDocument source, Document document, PandocCommand pandoc, ConversionResources resources
) {

    /**
     * Chooses the conversion that produces one format.
     *
     * @param format the format to produce
     * @return the conversion producing it, which has not been run yet
     */
    Rendering of(OutputFormat format) {
        return switch (format) {
            case HTML -> new HtmlConversion(this.source(), new CitationTree(new CitationReading(this.document())));
            case PDF -> new PdfConversion(
                this.source(), new CitationTree(new CitationReading(this.document())), this.resources()
            );
            case DOCX -> this.docx();
        };
    }

    /*
     * The DOCX route, which makes citation labels and reuse bodies explicit before DocBook conversion.
     */
    private Rendering docx() {
        return new DocxConversion(
            this.source(),
            new CitationTree(new CitationReading(this.document()), true),
            this.pandoc(),
            this.resources().reference()
        );
    }
}
