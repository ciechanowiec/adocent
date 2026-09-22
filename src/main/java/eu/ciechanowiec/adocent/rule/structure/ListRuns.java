package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.ListGroup;
import java.util.List;

/**
 * Actual native sibling groups, retaining independent parent and cell ownership.
 *
 * @param document the normal parsed document
 */
record ListRuns(Document document) {

    /**
     * Gives native ordered and unordered groups without regrouping source lines.
     *
     * @return groups from the assessed native reading
     */
    List<ListGroup> all() {
        return this.document().markup().structure().stream().flatMap(structure -> structure.lists().stream()).toList();
    }
}
