package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.api.SourceSpan;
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
     * @param startOffset the offset into the text of the fragment the stretch starts at
     * @param endOffset   the offset just past the last character of the stretch
     * @return the span of that stretch, stated against the files the lines were written in
     */
    public SourceSpan spanOf(int startOffset, int endOffset) {
        int last = Math.max(startOffset, endOffset - 1);
        int startIndex = this.indexOf(startOffset);
        int endIndex = this.indexOf(last);
        SourceLine startLine = this.source().at(this.firstLine() + startIndex);
        SourceLine endLine = this.source().at(this.firstLine() + endIndex);
        return new SourceSpan(
            startLine.path(),
            startLine.number(),
            this.columnOf(startIndex, startOffset),
            endLine.number(),
            this.columnOf(endIndex, last)
        );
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
