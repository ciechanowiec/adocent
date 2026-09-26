package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.IntStream;

/**
 * A stretch of the expanded sources that one element of the document was written in.
 *
 * <p>A fragment is what turns an offset into a piece of text back into a place in the sources. The
 * element is read as one text so that a sentence may run across a line break, and the fragment maps
 * any offset of that text back to the file, line and column it was written at. The first line may
 * start part of the way in and the last line may stop part of the way through, which is how the
 * wording of an inline admonition is addressed without the label in front of it, and how one cell of
 * a table row is addressed without the cells written beside it on the same line.
 *
 * @param source      the expanded sources the fragment is a stretch of
 * @param firstLine   the one-based number of the first line of the fragment in the expanded sources
 * @param firstColumn the one-based column of the first line the fragment starts at
 * @param lineCount   how many lines of the expanded sources the fragment spans
 * @param lastColumn  the one-based column of the last line the fragment ends at, taken inclusively
 */
public record SourceFragment(
    DocumentSource source, int firstLine, int firstColumn, int lineCount, int lastColumn
) {

    /**
     * Gives the fragment as one text, with the line breaks it was written with kept.
     *
     * @return the text of the fragment
     */
    public String raw() {
        return String.join("\n", this.texts());
    }

    /**
     * Gives the span of the whole fragment.
     *
     * @return the span covering every character of the fragment
     */
    public SourceSpan span() {
        return this.spanOf(0, this.raw().length());
    }

    /**
     * Gives the span of a stretch of the fragment.
     *
     * <p>A span names one file, so a stretch running past the end of the file it started in is cut
     * off where that file ends. The expanded sources are contiguous but the files behind them are
     * not: a paragraph beginning in one file and continuing into a file it includes is written in
     * two places, and a span naming the first file with a line number from the second names a line
     * that either does not exist or holds something else entirely. Cutting the span short reports
     * less than the whole stretch, and that is the point, because every line it does report is a
     * line an author can open at the place it names.
     *
     * @param startOffset the offset into the text of the fragment the stretch starts at
     * @param endOffset   the offset just past the last character of the stretch
     * @return the span of that stretch, stated against the file its first line was written in
     */
    public SourceSpan spanOf(int startOffset, int endOffset) {
        int last = Math.max(startOffset, endOffset - 1);
        int startIndex = this.indexOf(startOffset);
        int endIndex = this.indexOf(last);
        int within = this.contiguous(startIndex, endIndex);
        SourceLine startLine = this.source().at(this.firstLine() + startIndex);
        SourceLine endLine = this.source().at(this.firstLine() + within);
        return new SourceSpan(
            startLine.path(),
            startLine.number(),
            this.columnOf(startIndex, startOffset),
            endLine.number(),
            within == endIndex ? this.columnOf(endIndex, last) : Math.max(1, endLine.text().length())
        );
    }

    /*
     * How far the stretch runs before it leaves the file it began in. Two lines belong to the same
     * stretch of one file when they name that file and their numbers follow one another, and both
     * halves are needed: expansion returns to the including file after an included one ends, so the
     * lines around an include directive name the same file while a whole other file stands between
     * them.
     */
    private int contiguous(int startIndex, int endIndex) {
        int reached = startIndex;
        for (int index = startIndex + 1; index <= endIndex && this.follows(index); index += 1) {
            reached = index;
        }
        return reached;
    }

    private boolean follows(int index) {
        SourceLine earlier = this.source().at(this.firstLine() + index - 1);
        SourceLine later = this.source().at(this.firstLine() + index);
        return later.path().equals(earlier.path()) && later.number() == earlier.number() + 1;
    }

    private List<String> texts() {
        List<String> read = new ArrayList<>();
        IntStream.range(0, this.lineCount())
            .mapToObj(index -> this.source().at(this.firstLine() + index).text())
            .forEach(read::add);
        return List.copyOf(this.trimmed(read));
    }

    private List<String> trimmed(List<String> read) {
        List<String> cut = new ArrayList<>(read);
        String closing = cut.getLast();
        cut.set(cut.size() - 1, closing.substring(0, Math.clamp(this.lastColumn(), 0, closing.length())));
        String opening = cut.getFirst();
        cut.set(0, opening.substring(Math.min(this.firstColumn() - 1, opening.length())));
        return cut;
    }

    private List<Integer> starts() {
        Collection<Integer> offsets = new ArrayList<>();
        int running = 0;
        for (String text : this.texts()) {
            offsets.add(running);
            running += text.length() + 1;
        }
        return List.copyOf(offsets);
    }

    private int indexOf(int offset) {
        List<Integer> offsets = this.starts();
        int found = 0;
        for (int index = 0; index < offsets.size(); index += 1) {
            found = this.later(offsets, index, offset, found);
        }
        return found;
    }

    private int later(List<Integer> offsets, int index, int offset, int found) {
        return offsets.get(index) <= offset ? index : found;
    }

    private int columnOf(int index, int offset) {
        int within = offset - this.starts().get(index) + 1;
        return index == 0 ? within + this.firstColumn() - 1 : within;
    }
}
