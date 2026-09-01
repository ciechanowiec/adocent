package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.api.SourceSpan;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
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
    public List<Finding> findings(Document document) {
        return this.origin()
            .findings(document)
            .stream()
            .filter(finding -> this.outside(document, finding.span()))
            .toList();
    }

    boolean outside(Document document, SourceSpan span) {
        return span.startLine() != span.endLine()
            || document.source()
                .lines()
                .stream()
                .filter(line -> at(line, span))
                .allMatch(
                    line -> this.vocabulary()
                        .outsideName(line.text(), span.startColumn() - 1, span.endColumn())
                );
    }

    private static boolean at(SourceLine line, SourceSpan span) {
        return line.path().equals(span.path()) && line.number() == span.startLine();
    }
}
