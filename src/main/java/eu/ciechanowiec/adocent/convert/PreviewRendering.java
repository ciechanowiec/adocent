package eu.ciechanowiec.adocent.convert;

import java.util.List;

/**
 * One HTML rendering of a document made for a preview rather than for an output file.
 *
 * <p>The page is the one an HTML export writes, with every block that has a source location marked
 * with the position of its entry among the marks. The files are everything the rendering read beside
 * the document itself, so a reader keeping the rendering current knows what to keep an eye on.
 *
 * @param html  the rendered page
 * @param marks the source location of each marked block, in the order the marks number them
 * @param files the document, every file it includes, and every local image it references, each
 *              relative to the project repository root
 */
public record PreviewRendering(String html, List<PreviewMark> marks, List<String> files) {

    /**
     * Copies both lists so that the rendering states what it was given.
     */
    public PreviewRendering {
        marks = List.copyOf(marks);
        files = List.copyOf(files);
    }

    @Override
    public List<PreviewMark> marks() {
        return List.copyOf(this.marks);
    }

    @Override
    public List<String> files() {
        return List.copyOf(this.files);
    }
}
