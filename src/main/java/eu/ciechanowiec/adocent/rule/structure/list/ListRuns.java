package eu.ciechanowiec.adocent.rule.structure.list;

import eu.ciechanowiec.adocent.facts.parse.ListGroup;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.util.List;

/**
 * Actual native sibling groups, retaining independent parent and cell ownership.
 *
 * @param parsed the normal parsed document
 */
record ListRuns(ParsedDocument parsed) {

    /**
     * Gives native ordered and unordered groups without regrouping source lines.
     *
     * @return groups from the assessed native reading
     */
    List<ListGroup> all() {
        return this.parsed().facts().structure().lists();
    }
}
