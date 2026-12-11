package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.convert.docx.DocbookDocx;
import java.nio.file.Path;
import org.asciidoctor.extension.Treeprocessor;

/**
 * The document an office suite opens, produced along a route rather than by one rendering.
 *
 * <p>Nothing renders AsciiDoc as DOCX, so this is the one format of the three that is not a rendering
 * but a route of three legs. The citation apparatus and the label of every admonition are prepared in
 * the native tree, rendered as DocBook, written as a DOCX against a reference document, and corrected
 * into the document the project publishes. The legs run in that order, because each of them reads
 * what the leg before it wrote.
 *
 * <p>The DOCX is written in the language of the document, under the localized title of its table of
 * contents, with its code highlighted in the Rouge theme a rendered page of it uses. Pictures are read
 * from inside the project repository alone, against the directory of the document, because a DocBook
 * document points at them by paths relative to that directory.
 *
 * <p>The rendered DocBook is closed with a line break, because a document rendered through the library
 * ends without the one the command line writes and the difference would otherwise reach the output.
 *
 * @param document    the document to convert, which names the directory pictures are resolved against
 * @param preparation the native section and citation preparation for the DocBook route
 * @param theme       the name of the Rouge theme the code of the document is highlighted in
 * @param resources   the reference document, the project repository and note placement
 */
record DocxConversion(
    SourceDocument document, Treeprocessor preparation, String theme, ConversionResources resources
)
                     implements Rendering {

    private static final String CLOSING = "\n";

    @Override
    public void into(Path target) {
        DocxIntermediate intermediate = this.written(target);
        intermediate.formatting(target).applied();
        new WordNotes(this.resources().configured().footnotes()).applied(target);
    }

    /**
     * Writes the DOCX the writer makes of the document, before any correction is applied to it.
     *
     * @param target the file to write the DOCX to
     * @return the intermediate the DOCX was written from, whose marks the corrections are read against
     */
    DocxIntermediate written(Path target) {
        DocxIntermediate intermediate = this.intermediate();
        new DocbookDocx(
            this.resources().reference(), this.document().languageTag(), this.document().contents(),
            this.theme(), this.resources().repository()
        ).written(intermediate.text(), this.document().directory().toPath(), target);
        return intermediate;
    }

    /**
     * Renders the document as the marked DocBook the writer reads.
     *
     * @return the intermediate, together with the marks the written document is corrected by
     */
    DocxIntermediate intermediate() {
        return DocxIntermediate.of(
            new DocbookText(this.document(), new AdmonitionLabels(this.preparation())).rendered() + CLOSING
        );
    }
}
