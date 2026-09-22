package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.document.AsciidoctorEngine;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;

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
 * @param document  the original document whose directory resolves resources
 * @param citations the conversion-local citation transformation
 */
record DocbookText(SourceDocument document, CitationTree citations) {

    private static final String BACKEND = "docbook";

    /**
     * Renders the original file with its scoped citation preparation.
     *
     * @return the DocBook document the DOCX writer is to read
     */
    String rendered() {
        return new AsciidoctorEngine().converted(this.document().file(), this.options(), this.citations());
    }

    private Options options() {
        return Options.builder()
            .backend(BACKEND)
            .safe(SafeMode.UNSAFE)
            .standalone(true)
            .baseDir(this.document().directory())
            .toFile(false)
            .build();
    }
}
