package eu.ciechanowiec.adocent.document.wording;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The text one stretch of a document covers, read off the sources by line and column.
 *
 * <p>A span names lines and columns, so reading it back needs nothing but sources laid out in those
 * same lines and columns. The reading is therefore given the sources rather than finding them, which
 * is what lets one span be read twice over: once off the sources as written, and once off the
 * author-written wording view of {@link AuthorWording}, whose blanking keeps every line and column of
 * what it masks. The two readings are the same length character for character, so an offset into the
 * one addresses the same place as that offset into the other.
 *
 * <p>The lines a span covers are joined by single spaces, because an element written over several
 * lines is one element and its line breaks separate words rather than belonging to any of them.
 *
 * <p>The lines are placed under the file and the number each carries when the reading is made, so
 * that a span is read by walking the lines it names rather than every line of the document, because
 * a document has as many spans read off it as it has sentences. A file included twice carries the
 * same numbers twice, and the lines of both copies are read in the order the document holds them,
 * which is the order the sources give.
 */
public final class SpanText {

    private static final String BREAK = " ";

    private static final Comparator<Placed> IN_ORDER = Comparator.comparingInt(Placed::ordinal);

    private final Map<Address, List<Placed>> placed;

    private final List<SourceLine> lines;

    /**
     * Prepares to read the stretches of one document.
     *
     * @param source the sources to read the stretches off
     */
    public SpanText(DocumentSource source) {
        this.lines = source.lines();
        this.placed = Map.copyOf(
            IntStream.range(0, this.lines.size())
                .mapToObj(ordinal -> new Placed(ordinal, this.lines.get(ordinal)))
                .collect(Collectors.groupingBy(Placed::address, Collectors.toUnmodifiableList()))
        );
    }

    /**
     * Limits physical-span lookup to one native occurrence in the expanded source.
     *
     * @param position  the one-based expanded position of the occurrence
     * @param lineCount the number of lines in the occurrence
     * @return a reading that can't concatenate another include of the same physical lines
     */
    public SpanText within(int position, int lineCount) {
        return new SpanText(new DocumentSource(this.lines.subList(position - 1, position - 1 + lineCount)));
    }

    /**
     * Gives the text written inside one span.
     *
     * @param span the place in the sources to read
     * @return the text of that place, with its line breaks folded to single spaces
     */
    public String of(SourceSpan span) {
        return IntStream.rangeClosed(span.startLine(), span.endLine())
            .mapToObj(number -> this.placed.getOrDefault(new Address(span.path(), number), List.of()))
            .flatMap(List::stream)
            .sorted(IN_ORDER)
            .map(found -> covered(found.line(), span))
            .collect(Collectors.joining(BREAK));
    }

    /*
     * A line in the middle of a span is covered whole, while the first and the last line of it are
     * covered from the column the span opens at and up to the column it closes at. The columns are
     * held inside the line rather than trusted, because a span may close at the column a line would
     * have ended at had its last characters not been masked away.
     */
    private static String covered(SourceLine line, SourceSpan span) {
        String text = line.text();
        int from = line.number() == span.startLine()
            ? Math.min(span.startColumn() - 1, text.length())
            : 0;
        int upTo = line.number() == span.endLine()
            ? Math.min(span.endColumn(), text.length())
            : text.length();
        return from >= upTo ? "" : text.substring(from, upTo);
    }

    /*
     * The file and the number a line carries, which is what a span names a line by.
     */
    private record Address(Path path, int number) {
    }

    /*
     * One line and its place in the sources, which is what orders two lines that carry one address.
     */
    private record Placed(int ordinal, SourceLine line) {

        Address address() {
            return new Address(this.line().path(), this.line().number());
        }
    }
}
