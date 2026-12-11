package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.document.inline.CrossReference;
import eu.ciechanowiec.adocent.document.inline.CrossReferences;
import eu.ciechanowiec.adocent.document.inline.ReferenceBoundaries;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupLine;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Current-document references read together so supported display-text wrapping survives.
 *
 * @param lines      original lines with their markup contexts
 * @param boundaries native occurrence extents
 */
record MarkupReferences(List<MarkupLine> lines, ReferenceBoundaries boundaries) {

    MarkupReferences {
        lines = List.copyOf(lines);
    }

    static MarkupReferences of(ParsedDocument parsed) {
        Document document = parsed.document();
        return new MarkupReferences(
            new MarkupReading(parsed).lines(), new ReferenceBoundaries(
                document.source(), parsed.facts().structure().references().paragraphs()
            )
        );
    }

    /**
     * Gives local reference occurrences at their original opening columns.
     *
     * @return the references in expanded source order
     */
    List<ReferenceMark> all() {
        return this.allTargets().stream().filter(reference -> reference.occurrence().local()).toList();
    }

    /**
     * Gives references including separately supplied documents for target-aware checks.
     *
     * @return all supported occurrences in expanded source order
     */
    List<ReferenceMark> allTargets() {
        String text = this.lines().stream()
            .map(line -> line.prose() ? line.text() : "\0".repeat(line.text().length()))
            .collect(Collectors.joining("\n"));
        return new CrossReferences(text).all(this.boundaries()).stream()
            .map(reference -> this.mark(text, reference)).toList();
    }

    private ReferenceMark mark(String text, CrossReference reference) {
        String before = text.substring(0, reference.start());
        int line = (int) before.chars().filter(character -> character == '\n').count();
        int column = reference.start() - before.lastIndexOf('\n');
        return new ReferenceMark(
            this.lines().get(line), column, reference, line
        );
    }
}
