package eu.ciechanowiec.adocent.watch;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * The images of one rendering that differ from the last commit, as an open preview loads them.
 *
 * <p>Each image is named by its file and comes with the address it is served at as it is. An image
 * the last commit holds also comes with the address it is served at as it was, while its bytes are
 * held, and an image the last commit lacks is marked as added. The bytes themselves never travel with
 * the state, which every open preview is sent again on each change of the run.
 *
 * @param committed the images the served rendering shows as the last commit holds them
 * @param update    the number of the update that rendered the images, which tells each address apart
 */
record ShownPictures(CommittedImages committed, long update) {

    private static final String PATH = "path";

    private static final String WAS = "was";

    private static final String USES = "uses";

    /**
     * Gives the images as an open preview loads them.
     *
     * @param pictures every image of the rendering that differs from the last commit, as the copy of
     *                 adocent inside the image answered them
     * @return the images, as an array of objects
     */
    JsonNode of(JsonNode pictures) {
        ArrayNode shown = JsonMapper.shared().createArrayNode();
        pictures.valueStream().filter(picture -> picture.path(PATH).isString())
            .forEach(picture -> this.written(picture, shown.addObject()));
        return shown;
    }

    private void written(JsonNode picture, ObjectNode into) {
        String path = picture.path(PATH).asString();
        into.put(PATH, path);
        into.put("now", "%s?update=%d".formatted(ServedAddress.of(path), this.update()));
        JsonNode was = picture.path(WAS);
        boolean held = CommittedImages.named(was);
        into.put("added", !held);
        if (held && this.committed().at(was.asString()).isPresent()) {
            into.put(WAS, new CommittedAddress(was.asString()).path());
        }
        into.set(USES, picture.path(USES).isArray() ? picture.path(USES) : JsonMapper.shared().createArrayNode());
    }
}
