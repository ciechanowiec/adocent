package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.document.inline.CrossReference;
import eu.ciechanowiec.adocent.document.inline.CrossReferences;
import eu.ciechanowiec.adocent.document.inline.ReferenceBoundaries;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.memory.BoundedMemory;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupLine;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Current-document references read together so supported display-text wrapping survives.
 *
 * @param lines      original lines with their markup contexts
 * @param boundaries native occurrence extents
 */
record MarkupReferences(List<MarkupLine> lines, ReferenceBoundaries boundaries) {

    /*
     * Six rules ask for the references of the same document, each of them side by side with the others,
     * and reading them sweeps the whole document.
     */
    private static final BoundedMemory<ParsedDocument, List<ReferenceMark>> READ = BoundedMemory.ofDocuments();

    MarkupReferences {
        lines = List.copyOf(lines);
    }

    /**
     * Gives local reference occurrences at their original opening columns.
     *
     * @param parsed the document to read
     * @return the references in expanded source order
     */
    static List<ReferenceMark> all(ParsedDocument parsed) {
        return allTargets(parsed).stream().filter(reference -> reference.occurrence().local()).toList();
    }

    /**
     * Gives references including separately supplied documents for target-aware checks.
     *
     * @param parsed the document to read
     * @return all supported occurrences in expanded source order
     */
    static List<ReferenceMark> allTargets(ParsedDocument parsed) {
        return READ.recalled(parsed, read -> of(read).marks());
    }

    private static MarkupReferences of(ParsedDocument parsed) {
        Document document = parsed.document();
        return new MarkupReferences(
            new MarkupReading(parsed).lines(), new ReferenceBoundaries(
                document.source(), parsed.facts().structure().references().paragraphs()
            )
        );
    }

    private List<ReferenceMark> marks() {
        String text = this.lines().stream()
            .map(line -> line.prose() ? line.text() : "\0".repeat(line.text().length()))
            .collect(Collectors.joining("\n"));
        int[] starts = this.starts();
        return new CrossReferences(text).all(this.boundaries()).stream()
            .map(reference -> this.mark(starts, reference)).toList();
    }

    /*
     * The offset each line starts at in the lines joined by line breaks.
     */
    private int[] starts() {
        int[] starts = this.lines().stream().mapToInt(line -> line.text().length() + 1).toArray();
        Arrays.parallelPrefix(starts, Integer::sum);
        return IntStream.concat(IntStream.of(0), Arrays.stream(starts)).limit(starts.length).toArray();
    }

    private ReferenceMark mark(int[] starts, CrossReference reference) {
        int found = Arrays.binarySearch(starts, reference.start());
        int line = found >= 0 ? found : -found - 2;
        return new ReferenceMark(this.lines().get(line), reference.start() - starts[line] + 1, reference, line);
    }
}
