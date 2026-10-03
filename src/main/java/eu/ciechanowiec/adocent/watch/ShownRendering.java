package eu.ciechanowiec.adocent.watch;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * One rendering as an open preview loads it.
 *
 * @param update the number of the update that rendered it
 * @param url    the address the rendering is served at, relative to the preview address
 * @param at     when the rendering was made, written as the report writes a time
 * @param marks  the source location of each marked block, as an array of path and line pairs
 */
record ShownRendering(long update, String url, String at, JsonNode marks) {

    void written(ObjectNode into) {
        into.put("update", this.update());
        into.put("url", this.url());
        into.put("at", this.at());
        into.set("marks", this.marks());
    }
}
