package eu.ciechanowiec.adocent.convert;

import java.nio.file.Path;
import org.asciidoctor.extension.Treeprocessor;

/**
 * The document an office suite opens, produced along a route rather than by one rendering.
 *
 * <p>Nothing renders AsciiDoc as DOCX, so this is the one format of the three that is not a rendering
 * but a route of three legs. The citation apparatus is prepared in the native tree, rendered as
 * DocBook, written as a DOCX against a reference document, and corrected into the document the project
 * publishes. The legs run in that order, because each of them reads what the leg before it wrote.
 *
 * <p>The rendered DocBook is closed with a line break, because a document rendered through the library
 * ends without the one the command line writes and the difference would otherwise reach the output.
 * The labels of blocks are marked before the examples are, because marking a label reads the
 * intermediate as the renderer wrote it, while the examples are read for boundaries the written
 * document is corrected against.
 *
 * @param document    the document to convert, which names the directory the writer is called in
 * @param preparation the native section and citation preparation for the DocBook route
 * @param command     the Pandoc executable to call
 * @param reference   the DOCX whose styles the output is written with
 */
record DocxConversion(SourceDocument document, Treeprocessor preparation, PandocCommand command, Path reference)
                     implements Rendering {

    private static final String CLOSING = "\n";

    @Override
    public void into(Path target) {
        ExampleDocbook docbook = ExampleDocbook.in(
            new EmphasizedBlockLabels().applied(
                new DocbookText(this.document(), this.preparation()).rendered() + CLOSING
            )
        );
        new PandocRun(this.command(), this.document())
            .converted(docbook.text(), this.reference(), target);
        new DocxFormatting(target, docbook.boundaries()).applied();
    }
}
