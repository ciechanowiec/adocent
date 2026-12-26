package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.util.List;

/**
 * One HTML rendering of a document made for a preview rather than for an output file.
 *
 * <p>The page is the one an HTML export writes, with every block that has a source location marked
 * with the position of its entry among the marks. The files are everything the rendering read beside
 * the document itself, so a reader keeping the rendering current knows what to keep an eye on.
 *
 * <p>The parsed document the page was rendered from is kept beside it, because a lint of the same
 * state of the files reads the same document and need not parse it again.
 *
 * @param html     the rendered page
 * @param marks    the source location of each marked block, in the order the marks number them
 * @param files    the document, every file it includes, and every local image it references, each
 *                 relative to the project repository root
 * @param pictures every local image the page shows, with the source location of each macro showing it
 * @param parsed   the parsed document the page was rendered from
 */
public record PreviewRendering(
    String html, List<PreviewMark> marks, List<String> files, List<PreviewPicture> pictures, ParsedDocument parsed
) {

    /**
     * Copies the lists so that the rendering states what it was given.
     */
    public PreviewRendering {
        marks = List.copyOf(marks);
        files = List.copyOf(files);
        pictures = List.copyOf(pictures);
    }

    @Override
    public List<PreviewMark> marks() {
        return List.copyOf(this.marks);
    }

    @Override
    public List<String> files() {
        return List.copyOf(this.files);
    }

    @Override
    public List<PreviewPicture> pictures() {
        return List.copyOf(this.pictures);
    }
}
