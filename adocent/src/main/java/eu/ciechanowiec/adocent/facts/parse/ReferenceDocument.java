package eu.ciechanowiec.adocent.facts.parse;

import eu.ciechanowiec.adocent.facts.Anchor;
import java.nio.file.Path;
import java.util.List;

/**
 * Target facts assessed from one locally supplied document without following its outgoing references.
 *
 * @param input    the repository-relative document path
 * @param headings native titles, identifiers and section roles
 * @param anchors  explicitly declared anchors
 */
public record ReferenceDocument(Path input, List<ParsedHeading> headings, List<Anchor> anchors) {

    /**
     * Retains immutable target facts.
     */
    public ReferenceDocument {
        headings = List.copyOf(headings);
        anchors = List.copyOf(anchors);
    }
}
