package eu.ciechanowiec.adocent.facts;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * The AsciiDoc sources of one document after every include directive has been expanded.
 *
 * <p>The lines are the lines Asciidoctor is handed, in the order it is handed them, and each of them
 * still names the file and the line number it was written at. A line number of this source is
 * therefore an address Asciidoctor understands, while the line it addresses is an address a reader of
 * the sources understands, and the whole of the mapping between the two lives here.
 *
 * <p>The sources are a value: two of them holding the same lines are equal. They are the key of every
 * reading a lint run remembers about a document, so the hash of the lines is computed once, when the
 * sources are assembled, rather than from every line on every lookup.
 */
public final class DocumentSource {

    private final List<SourceLine> lines;

    private final int hash;

    private final int[] starts;

    /**
     * Copies the lines so that the sources stay the sources they were read as.
     *
     * @param lines the expanded lines, in the order Asciidoctor reads them
     */
    public DocumentSource(List<SourceLine> lines) {
        this.lines = List.copyOf(lines);
        this.hash = this.lines.hashCode();
        this.starts = starts(this.lines);
    }

    /*
     * Where each line starts in the text the lines join into, followed by where a line after the
     * last one would start, so that an offset is found without adding up the lines before it.
     */
    private static int[] starts(List<SourceLine> lines) {
        int[] starts = new int[lines.size() + 1];
        for (int index = 0; index < lines.size(); index += 1) {
            starts[index + 1] = starts[index] + lines.get(index).text().length() + 1;
        }
        return starts;
    }

    /**
     * Gives the expanded lines.
     *
     * @return the expanded lines, in the order Asciidoctor reads them
     */
    public List<SourceLine> lines() {
        return this.lines;
    }

    /**
     * Gives the expanded sources as the one text Asciidoctor parses.
     *
     * @return the lines joined by line feeds
     */
    public String text() {
        return this.lines().stream().map(SourceLine::text).collect(Collectors.joining("\n"));
    }

    /**
     * Counts the expanded lines.
     *
     * @return how many lines the expanded sources hold
     */
    public int count() {
        return this.lines().size();
    }

    /**
     * Finds one expanded line by the number Asciidoctor addresses it with.
     *
     * @param number the one-based number of the line in the expanded sources
     * @return the line written at that position
     * @throws FailedRunException when the expanded sources hold no line at that position
     */
    public SourceLine at(int number) {
        List<SourceLine> read = this.lines();
        if (number < 1 || number > read.size()) {
            throw new FailedRunException(
                "The document sources hold no line numbered %d".formatted(number)
            );
        }
        return read.get(number - 1);
    }

    /**
     * Gives where one expanded line starts in the text the lines join into.
     *
     * @param number the one-based number of the line in the expanded sources, or the number after
     *               the last line for where a line following the text would start
     * @return the zero-based offset of the first character of that line in {@link #text()}
     * @throws FailedRunException when the number is below one or past the line after the last
     */
    public int offset(int number) {
        if (number < 1 || number > this.count() + 1) {
            throw new FailedRunException(
                "The document sources hold no line numbered %d".formatted(number)
            );
        }
        return this.starts[number - 1];
    }

    /**
     * Finds the expanded line one offset of the joined text lies on.
     *
     * <p>The line is found among the starts the sources keep, so finding it takes time growing with
     * the logarithm of the line count rather than with the line count.
     *
     * @param offset the zero-based offset into {@link #text()}
     * @return the one-based number of the last line starting at or before the offset, or the number
     *         of the first line for an offset before the text
     */
    public int lineAt(int offset) {
        int found = Arrays.binarySearch(this.starts, 0, this.count(), offset);
        int insertion = -found - 1;
        int index = found >= 0 ? found : insertion - 1;
        return Math.max(index, 0) + 1;
    }

    /**
     * Finds the text of the line a one-line span lies on.
     *
     * <p>A span names the file and the line it was written at rather than a line of the expanded
     * sources, so the line is found by that file and line number. A file included twice gives the
     * same text at each place.
     *
     * @param span the span to read
     * @return the text of that line, or nothing when the span runs over several lines, reaches past
     *         the end of its line or names a line these sources do not hold
     */
    public Optional<String> written(SourceSpan span) {
        return this.lines().stream()
            .filter(line -> line.path().equals(span.path()) && line.number() == span.startLine())
            .map(SourceLine::text)
            .filter(text -> span.startLine() == span.endLine() && span.endColumn() <= text.length())
            .findFirst();
    }

    /**
     * Gives the span of a stretch of one expanded line.
     *
     * @param number      the one-based number of the line in the expanded sources
     * @param startColumn the one-based column the stretch starts at
     * @param endColumn   the one-based column of the last character of the stretch
     * @return the span of that stretch, stated against the file the line was written in
     * @throws FailedRunException when the expanded sources hold no line at that position
     */
    public SourceSpan spanIn(int number, int startColumn, int endColumn) {
        SourceLine line = this.at(number);
        return new SourceSpan(line.path(), line.number(), startColumn, line.number(), endColumn);
    }

    @Override
    public boolean equals(Object other) {
        boolean same = this == other;
        boolean alike = other instanceof DocumentSource source && this.hash == source.hash
            && this.lines.equals(source.lines);
        return same || alike;
    }

    @Override
    public int hashCode() {
        return this.hash;
    }

    @Override
    public String toString() {
        return "DocumentSource[lines=%s]".formatted(this.lines);
    }
}
