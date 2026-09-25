package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Requires an abstract the document marks with the native {@code abstract} style to open the document.
 *
 * <p>Only the position of a marked abstract is read. Whether the document needs an abstract at all,
 * whether an unmarked opening paragraph is one, and what the abstract says remain the author's
 * judgment.
 */
record OpeningAbstract() implements BuiltInCheck {

    private static final String MESSAGE = "A marked abstract opens the document, but a section heading, "
        + "paragraph, list or earlier marked abstract comes before it";

    @Override
    public RuleId id() {
        return StructureReading.rule("AbstractPosition");
    }

    @Override
    public List<Finding> findings(Document document) {
        return document.markup().structure().stream()
            .flatMap(structure -> structure.references().abstracts().stream())
            .filter(marked -> !marked.opening())
            .map(marked -> Finding.at(document.source().at(marked.position()), MESSAGE))
            .toList();
    }
}
