package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.config.FootnotePlacement;
import eu.ciechanowiec.adocent.convert.docx.DocxConversion;
import eu.ciechanowiec.adocent.convert.html.HtmlConversion;
import eu.ciechanowiec.adocent.convert.pdf.CompactedPdf;
import eu.ciechanowiec.adocent.convert.pdf.PdfConversion;
import eu.ciechanowiec.adocent.convert.rendering.ConversionResources;
import eu.ciechanowiec.adocent.convert.rendering.Rendering;
import eu.ciechanowiec.adocent.convert.rendering.SourceDocument;
import eu.ciechanowiec.adocent.convert.tree.CitationTree;
import eu.ciechanowiec.adocent.convert.tree.ExportTree;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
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
 * @param resources the themes, fonts and reference documents the run is styled by
 */
record Renderings(SourceDocument source, ParsedDocument parsed, ConversionResources resources) {

    /**
     * Chooses the conversion that produces one format.
     *
     * @param format the format to produce
     * @return the conversion producing it, which has not been run yet
     */
    Rendering of(OutputFormat format) {
        return switch (format) {
            case HTML -> new HtmlConversion(this.source(), this.tree(false));
            case PDF -> new CompactedPdf(
                new PdfConversion(this.source(), this.tree(this.floating()), this.resources())
            );
            case DOCX -> this.docx();
        };
    }

    /**
     * Prepares the marking of one preview rendering, ahead of the preparation an HTML export makes.
     *
     * @return the marking, which collects the marks of the conversion it serves
     */
    SourceMarks marks() {
        return new SourceMarks(this.resources().repository(), this.tree(false));
    }

    /**
     * Chooses the conversion that renders a preview, marked by the given marking.
     *
     * @param marks the marking the rendering is made with
     * @return the conversion producing the page, which has not been run yet
     */
    Rendering preview(SourceMarks marks) {
        return new HtmlConversion(this.source(), marks);
    }

    /**
     * Chooses the DOCX route.
     *
     * @return the conversion producing the DOCX, which has not been run yet
     */
    DocxConversion docx() {
        return DocxConversion.of(this.source(), this.parsed(), this.resources());
    }

    private boolean floating() {
        return this.resources().configured().footnotes() == FootnotePlacement.FLOATING;
    }

    private Treeprocessor tree(boolean expand) {
        return new ExportTree(
            new CitationTree(new CitationReading(this.parsed()), false, expand), this.resources(), this.parsed()
        );
    }
}
