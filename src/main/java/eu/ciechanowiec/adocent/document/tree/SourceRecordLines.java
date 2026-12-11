package eu.ciechanowiec.adocent.document.tree;

import eu.ciechanowiec.adocent.document.bibliography.EntryBlock;
import eu.ciechanowiec.adocent.document.bibliography.WrittenLine;
import eu.ciechanowiec.adocent.document.line.QuotationLines;
import eu.ciechanowiec.adocent.document.line.SourceContext;
import eu.ciechanowiec.adocent.document.line.SourceContexts;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * Conservative metadata protection within one proved native source record's physical extent.
 *
 * @param source the expanded source
 * @param start  the proved item position, or the line before an orphan's first term
 * @param end    the next native outer boundary, exclusive
 */
record SourceRecordLines(DocumentSource source, int start, int end) {

    /**
     * Protects field-form lines without projecting them into the schema.
     *
     * @return field slots before child, block or prose content, excluding displayed contexts
     */
    List<Integer> metadata() {
        List<SourceContext> contexts = new SourceContexts(this.source()).lines();
        Set<Integer> quotations = new QuotationLines(this.source()).lines();
        return IntStream.range(this.start() + 1, this.end()).boxed()
            .takeWhile(number -> continuing(this.source().at(number)))
            .filter(number -> contexts.get(number - 1).outer() && !quotations.contains(number))
            .filter(number -> field(this.source().at(number))).toList();
    }

    /**
     * Recognizes preprocessing that makes the list buffer's cursor correspondence unavailable.
     *
     * @return whether a directive precedes a field slot in this record
     */
    boolean preprocessed() {
        List<SourceContext> contexts = new SourceContexts(this.source()).lines();
        return IntStream.range(this.start() + 1, this.end())
            .filter(number -> contexts.get(number - 1).outer())
            .filter(number -> new WrittenLine(this.source().at(number)).written())
            .filter(number -> substantive(this.source().at(number))).max().stream()
            .anyMatch(
                last -> IntStream.rangeClosed(this.start() + 1, last)
                    .anyMatch(number -> !new WrittenLine(this.source().at(number)).written())
            );
    }

    private static boolean substantive(SourceLine line) {
        String text = line.text().strip();
        return !text.isBlank() && !(text.startsWith("[") && text.endsWith("]"));
    }

    private static boolean continuing(SourceLine line) {
        boolean ordinary = EntryBlock.continuing(line) && (EntryBlock.field(line).isEmpty() || field(line));
        return ordinary || !new WrittenLine(line).written() || line.text().strip().startsWith("//");
    }

    private static boolean field(SourceLine line) {
        String text = line.text().strip();
        return new WrittenLine(line).written() && EntryBlock.field(line).isPresent()
            && !text.startsWith(":::", text.indexOf("::"));
    }
}
