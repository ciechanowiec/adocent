package eu.ciechanowiec.adocent.worker;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * The images of a rendering that differ from the last commit, with the committed bytes a host
 * still needs to show them as they were.
 *
 * @param changes every image that differs
 * @param blobs   the Base64 bytes of each committed object the host doesn't hold yet, by object name
 */
record PictureChanges(List<PictureChange> changes, Map<String, String> blobs) {

    static final PictureChanges NONE = new PictureChanges(List.of(), Map.of());

    PictureChanges {
        changes = List.copyOf(changes);
        blobs = Map.copyOf(blobs);
    }

    @Override
    public List<PictureChange> changes() {
        return List.copyOf(this.changes);
    }

    @Override
    public Map<String, String> blobs() {
        return Map.copyOf(this.blobs);
    }

    /**
     * Writes every image that differs, as the answer about a rendering carries it.
     *
     * @return the images, as an array of objects
     */
    JsonNode written() {
        ArrayNode written = JsonMapper.shared().createArrayNode();
        this.changes().forEach(change -> change.written(written));
        return written;
    }

    /**
     * Writes the committed bytes the host still needs, as the answer about a rendering carries them.
     *
     * @return the bytes of each object, by object name, in the order of the names
     */
    JsonNode carried() {
        ObjectNode carried = JsonMapper.shared().createObjectNode();
        new TreeMap<>(this.blobs()).forEach(carried::put);
        return carried;
    }
}
