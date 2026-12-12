package eu.ciechanowiec.adocent.convert.docx;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import eu.ciechanowiec.adocent.convert.rendering.SourceDocument;
import eu.ciechanowiec.adocent.document.engine.AsciidoctorEngine;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.asciidoctor.extension.Treeprocessor;

/**
 * One document rendered as the DocBook a DOCX conversion is built out of.
 *
 * <p>Nothing renders AsciiDoc as DOCX directly, so the conversion goes through DocBook, which is the
 * one markup both the AsciiDoc renderer writes and the DOCX writer reads. The DocBook is handed on as
 * text rather than written down, because it is an intermediate of the conversion rather than anything
 * the project of the author is meant to keep.
 *
 * <p>Native include processing retains the original file's resources and attributes. The scoped
 * citation transformation labels references and expands reuses before inline conversion.
 *
 * @param document    the original document whose directory resolves resources
 * @param preparation the conversion-local section and citation preparation
 */
@SuppressFBWarnings(
    justification = "Asciidoctor registers the tree processor itself, and a JRuby extension cannot be copied",
    value = "EI_EXPOSE_REP"
)
public record DocbookText(SourceDocument document, Treeprocessor preparation) {

    private static final String BACKEND = "docbook";

    /**
     * Renders the original file with its scoped citation preparation.
     *
     * @return the DocBook document the DOCX writer is to read
     */
    public String rendered() {
        return new DocbookCodeLinks(
            new AsciidoctorEngine().converted(this.document().file(), this.options(), this.preparation())
        ).normalized();
    }

    private Options options() {
        return Options.builder()
            .backend(BACKEND)
            .safe(SafeMode.UNSAFE)
            .sourcemap(true)
            .standalone(true)
            .attributes(this.document().wording().builder().build())
            .baseDir(this.document().directory())
            .toFile(false)
            .build();
    }
}
