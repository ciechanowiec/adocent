package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;

/**
 * Exact declared names that contain a finding's physical source span.
 *
 * <p>Only the complete case-sensitive name protects its components. A name on another line or in
 * another source file cannot cover the finding, and a single-line name cannot cover a multiline finding.
 *
 * @param document   the document whose original source contains the names
 * @param vocabulary the names declared by the project
 */
public record NamedWording(Document document, Vocabulary vocabulary) {

    /**
     * Says whether the span lies outside every complete name at its physical source location.
     *
     * @param span the original diagnostic location
     * @return whether ordinary wording checks still apply at this location
     */
    public boolean outside(SourceSpan span) {
        return span.startLine() != span.endLine()
            || this.document().source()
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
