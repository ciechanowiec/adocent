package eu.ciechanowiec.adocent.watch;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * The findings of one lint, as an open preview shows them.
 *
 * @param update   the number of the update whose state was linted
 * @param findings the findings, as the array the machine answer of a lint run holds
 */
record ShownFindings(long update, JsonNode findings) {

    void written(ObjectNode into) {
        into.put("update", this.update());
        into.set("findings", this.findings());
    }
}
