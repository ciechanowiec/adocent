package eu.ciechanowiec.adocent.rule;

import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.util.List;

/**
 * One built-in rule that reads the document model alone.
 *
 * <p>A rule that needs only the document model checks that model alone. The native facts
 * of the parse are left behind for it, so a rule of this kind cannot come to depend on one of them by
 * accident. Few built-in rules are of this kind, because most read the wording of a document through
 * the author-wording view, which masks bibliography metadata by the native source records.
 */
public interface DocumentCheck extends BuiltInCheck {

    /**
     * Checks one document.
     *
     * @param document the parsed document, which the rule reads and never changes
     * @return the findings the rule raises, in the order it raises them
     */
    List<Finding> findings(Document document);

    @Override
    default List<Finding> findings(ParsedDocument parsed) {
        return this.findings(parsed.document());
    }
}
