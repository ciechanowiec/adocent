package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.NamedWording;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;

/**
 * One prose check read outside the exact names a document declares.
 *
 * <p>A name fixes its own words. The prose surrounding it remains the author's wording, while a
 * finding wholly inside the complete name objects to wording the project did not choose. A partial
 * phrase and the same component elsewhere remain ordinary prose.
 *
 * @param origin     the prose check being bounded
 * @param vocabulary the names the document declares
 */
record NamedProse(BuiltInCheck origin, Vocabulary vocabulary) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return this.origin().id();
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return this.origin()
            .findings(parsed)
            .stream()
            .filter(finding -> this.outside(parsed.document(), finding.span()))
            .toList();
    }

    boolean outside(Document document, SourceSpan span) {
        return new NamedWording(document, this.vocabulary()).outside(span);
    }
}
