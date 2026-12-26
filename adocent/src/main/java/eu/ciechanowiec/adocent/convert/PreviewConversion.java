package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import java.nio.file.Path;
import java.util.List;

/**
 * One rendering of a document for a preview, made the way the HTML export is made.
 *
 * <p>The page goes through the same preparation as the export, so a preview shows what the export
 * would, and its blocks are marked with where they were written. The files the document pulls in are
 * named beside the page, so whoever keeps the preview current knows which files to watch.
 *
 * @param repository the project repository the document belongs to
 * @param input      the document
 * @param parsed     the parsed document, read for what it pulls in
 * @param renderings the conversions the run is set up with
 */
record PreviewConversion(ProjectRepository repository, SafePath input, ParsedDocument parsed, Renderings renderings) {

    /**
     * Renders the page.
     *
     * @return the page, the marks its blocks carry, the files the document pulls in, the images it
     *         shows with where each is shown from, and the parsed document the page was rendered from
     */
    PreviewRendering rendered() {
        Path root = this.repository().root();
        LocalReferences references = new LocalReferences(this.repository(), this.input(), this.parsed().document());
        List<String> files = references.files().stream()
            .map(file -> root.relativize(file.value()).toString())
            .distinct()
            .toList();
        SourceMarks marks = this.renderings().marks();
        String html = ScratchPage.written(this.renderings().preview(marks));
        return new PreviewRendering(html, marks.marks(), files, references.images(), this.parsed());
    }
}
