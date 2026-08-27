package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.document.AsciidoctorEngine;
import org.asciidoctor.Attributes;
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
 * <p>What is rendered is the prepared sources rather than the file on disk, because the preparation is
 * what the DOCX route needs and the file on disk is what the author wrote. Everything else is what the
 * other two formats are rendered with, so the three of them read the same includes and the same images.
 *
 * @param document the document being converted, which names the directory paths are resolved against
 * @param prepared the sources to render, already flattened for this route
 */
record DocbookText(SourceDocument document, String prepared) {

    private static final String BACKEND = "docbook";

    /**
     * Renders the prepared sources.
     *
     * @return the DocBook document the DOCX writer is to read
     */
    String rendered() {
        return new AsciidoctorEngine().converted(this.prepared(), this.options());
    }

    private Options options() {
        return Options.builder()
            .backend(BACKEND)
            .safe(SafeMode.UNSAFE)
            .standalone(true)
            .baseDir(this.document().directory())
            .toFile(false)
            .attributes(Attributes.builder().allowUriRead(true).build())
            .build();
    }
}
