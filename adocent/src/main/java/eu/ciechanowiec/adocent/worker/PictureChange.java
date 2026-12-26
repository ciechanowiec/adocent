package eu.ciechanowiec.adocent.worker;

import eu.ciechanowiec.adocent.convert.PreviewMark;
import java.util.List;
import java.util.Optional;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * One local image whose file differs from the last commit.
 *
 * <p>The image as it was is named by the Git object holding its committed bytes, so whoever shows it
 * fetches those bytes once however often the image is answered about. An image the last commit lacks
 * names no object, because it was not there.
 *
 * @param path the image file, relative to the project repository root
 * @param was  the object holding the image as the last commit holds it, absent for an added image
 * @param uses the source location of each macro that shows the image
 */
record PictureChange(String path, Optional<String> was, List<PreviewMark> uses) {

    /**
     * Copies the uses so that the change states what it was given.
     */
    PictureChange {
        uses = List.copyOf(uses);
    }

    @Override
    public List<PreviewMark> uses() {
        return List.copyOf(this.uses);
    }

    void written(ArrayNode into) {
        ObjectNode change = into.addObject();
        change.put("path", this.path());
        this.was().ifPresent(object -> change.put("was", object));
        ArrayNode shown = change.putArray("uses");
        this.uses().forEach(use -> shown.addArray().add(use.path()).add(use.line()));
    }
}
