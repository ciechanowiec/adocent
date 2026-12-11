package eu.ciechanowiec.adocent.rule.structure.heading;

import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.StructureMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;

/**
 * Requires an abstract the document marks with the native {@code abstract} style to open the document.
 *
 * <p>Only the position of a marked abstract is read. Whether the document needs an abstract at all,
 * whether an unmarked opening paragraph is one, and what the abstract says remain the author's
 * judgment.
 */
record OpeningAbstract() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return StructureReading.rule("AbstractPosition");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        String message = WordingCatalog.carried().text(StructureMessage.ABSTRACT_POSITION, document.language());
        return parsed.facts().structure().references().abstracts().stream()
            .filter(marked -> !marked.opening())
            .map(marked -> Finding.at(document.source().at(marked.position()), message))
            .toList();
    }
}
