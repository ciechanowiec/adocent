package eu.ciechanowiec.adocent.document.line;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.asciidoctor.ast.Cursor;
import org.asciidoctor.ast.StructuralNode;

/**
 * The finding of the stretch of sources that one parsed node was written in.
 *
 * <p>The parser reports where a node begins, but what it reports is the first line of the node
 * rather than the first line of its text: a delimited block is reported at its delimiter, and an
 * inline admonition at the label in front of the wording. The text itself is therefore looked for in
 * the retained sources near the reported line, and the column it is found at is the column a finding
 * about that text names.
 *
 * @param source the expanded sources to look in
 * @param origin the native cell whose first source line constrains column lookup
 */
public record NodeSpan(DocumentSource source, Optional<SourceFragment> origin) {

    private static final int WINDOW = 8;

    /**
     * Places nodes in the sources without a native cell to constrain the column lookup.
     *
     * @param source the expanded sources the parser read
     */
    public NodeSpan(DocumentSource source) {
        this(source, Optional.empty());
    }

    /**
     * Places nodes within one native cell, whose first source line constrains the column lookup.
     *
     * @param fragment the cell
     * @return the placement constrained by the cell
     */
    public NodeSpan within(SourceFragment fragment) {
        return new NodeSpan(this.source(), Optional.of(fragment));
    }

    /**
     * Gives the line the parser reported a node at.
     *
     * @param node the parsed node
     * @return the one-based line of the expanded sources, or the first line when none was reported
     */
    public static int reportedLine(StructuralNode node) {
        return Optional.ofNullable(node.getSourceLocation()).map(Cursor::getLineNumber).orElse(1);
    }

    /**
     * Finds the stretch of sources that a node's text was written in.
     *
     * @param node    the parsed node whose text is being placed
     * @param content the lines of text the node carries
     * @return the fragment the text was written in
     */
    public SourceFragment fragmentOf(StructuralNode node, List<String> content) {
        return this.fragment(reportedLine(node), content, 1);
    }

    /**
     * Finds the stretch of sources that the title of a block was written in.
     *
     * <p>A title is written on a line of its own above the block it titles, and the parser reports
     * the block rather than the title, so the title is looked for on the lines just above.
     *
     * @param node    the parsed node the title belongs to
     * @param written the title as the parser read it
     * @return the fragment the title was written in, or nothing when no line above holds it
     */
    public Optional<SourceFragment> titleOf(StructuralNode node, CharSequence written) {
        String marked = "." + written;
        int reported = reportedLine(node);
        return IntStream.rangeClosed(Math.max(1, reported - WINDOW), Math.clamp(reported, 1, this.source().count()))
            .boxed()
            .sorted(Comparator.reverseOrder())
            .filter(line -> this.source().at(line).text().strip().equals(marked))
            .findFirst()
            .map(line -> this.title(line, marked, written.length()));
    }

    private SourceFragment title(int line, String marked, int length) {
        int start = this.source().at(line).text().indexOf(marked) + 2;
        return new SourceFragment(this.source(), line, start, 1, start + length - 1);
    }

    /**
     * Finds the stretch of sources that a piece of text was written in.
     *
     * @param reported   the line the parser reported the text at
     * @param content    the lines of the text
     * @param fromColumn the one-based column of the reported line to start looking at
     * @return the fragment the text was written in
     */
    public SourceFragment fragment(int reported, List<String> content, int fromColumn) {
        String first = content.isEmpty() ? "" : content.getFirst().strip();
        int start = this.startLine(reported, first, fromColumn);
        int column = this.startColumn(start, first, start == reported ? fromColumn : 1);
        int span = Math.clamp(content.size(), 1, this.source().count() - start + 1);
        return new SourceFragment(this.source(), start, column, span, this.lastColumn(start, span, column, first));
    }

    private int lastColumn(int start, int span, int column, CharSequence first) {
        if (span == 1) {
            return column + first.length() - 1;
        }
        return this.source().at(start + span - 1).text().length();
    }

    private int startLine(int reported, String first, int fromColumn) {
        return this.candidates(reported)
            .filter(line -> this.holds(line, first, line == reported ? fromColumn : 1))
            .findFirst()
            .orElse(Math.clamp(reported, 1, Math.max(1, this.source().count())));
    }

    private int startColumn(int line, String first, int fromColumn) {
        return this.found(line, first, fromColumn).orElse(fromColumn);
    }

    private IntStream candidates(int reported) {
        int highest = this.origin().filter(scope -> scope.lineCount() == 1 && reported == scope.firstLine())
            .map(SourceFragment::firstLine).orElse(this.source().count());
        return IntStream.rangeClosed(
            Math.clamp(reported, 1, Math.max(1, highest)), Math.min(reported + WINDOW, highest)
        );
    }

    private boolean holds(int line, String first, int fromColumn) {
        return this.found(line, first, fromColumn).isPresent();
    }

    private Optional<Integer> found(int line, String first, int fromColumn) {
        String written = this.source().at(line).text();
        Optional<SourceFragment> firstLine = this.origin().filter(scope -> scope.firstLine() == line);
        int beginning = Math.max(fromColumn, firstLine.map(SourceFragment::firstColumn).orElse(1));
        int ending = firstLine.filter(scope -> scope.lineCount() == 1).map(SourceFragment::lastColumn)
            .orElse(written.length());
        String text = written.substring(0, Math.clamp(ending, 0, written.length()));
        if (first.isEmpty()) {
            return text.isBlank() ? Optional.of(beginning) : Optional.empty();
        }
        int at = text.indexOf(first, Math.max(0, beginning - 1));
        return at < 0 ? Optional.empty() : Optional.of(at + 1);
    }
}
