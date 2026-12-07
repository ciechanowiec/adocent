package eu.ciechanowiec.adocent.convert;

import java.util.List;

/**
 * One local image a preview rendering shows, with every place it is shown from.
 *
 * <p>The image is named by its file, and each use by the source location of the macro that shows it,
 * so a page showing the rendering can point at the image wherever it stands, even when the line that
 * names it did not change.
 *
 * @param path the image file, relative to the project repository root
 * @param uses the source location of each macro that shows the image, in the order of the sources
 */
public record PreviewPicture(String path, List<PreviewMark> uses) {

    /**
     * Copies the uses so that the image states what it was given.
     */
    public PreviewPicture {
        uses = List.copyOf(uses);
    }

    @Override
    public List<PreviewMark> uses() {
        return List.copyOf(this.uses);
    }
}
