package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.config.FootnotePlacement;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import org.asciidoctor.extension.Treeprocessor;

/**
 * Which conversion produces which format, over the one document a run converts.
 *
 * <p>Everything a converter needs is settled once, before any format is produced, so that the choice
 * of a converter is nothing but the choice. What the three converters share they share here rather
 * than each reading it for itself, and what only one of them needs it asks for at the moment it is
 * chosen.
 *
 * @param source    the document to convert, which names the directory a converter is called in
 * @param parsed    the parsed document a route that cannot read AsciiDoc is fed from
 * @param pandoc    the Pandoc executable a DOCX conversion calls
 * @param resources the themes, fonts and reference documents the run is styled by
 */
record Renderings(
    SourceDocument source, ParsedDocument parsed, PandocCommand pandoc, ConversionResources resources
) {

    /**
     * Chooses the conversion that produces one format.
     *
     * @param format the format to produce
     * @return the conversion producing it, which has not been run yet
     */
    Rendering of(OutputFormat format) {
        return switch (format) {
            case HTML -> new HtmlConversion(this.source(), this.tree(false, false));
            case PDF -> new PdfConversion(
                this.source(), this.tree(false, this.floating()), this.resources()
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
            this.tree(true, this.floating()),
            this.pandoc(),
            this.resources()
        );
    }

    private boolean floating() {
        return this.resources().configured().footnotes() == FootnotePlacement.FLOATING;
    }

    private Treeprocessor tree(boolean docx, boolean expand) {
        return new ExportTree(
            new CitationTree(new CitationReading(this.parsed()), docx, expand), this.resources(), this.parsed()
        );
    }
}
