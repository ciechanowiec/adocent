package eu.ciechanowiec.adocent.rule.structure.reading;

import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.ListItem;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import java.util.Collection;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What the renderer did with the markup an author wrote, read from the parse rather than guessed.
 *
 * <p>Three of the list rules are about markup the renderer silently refuses: a marker glued to the
 * paragraph above it, a continuation marker with no item to attach to, and a deeper list written
 * after a continuation paragraph. In each case Asciidoctor reports nothing and quietly turns the
 * markup into running text, which is why the defect is worth a rule at all. What the parse holds
 * afterwards is exactly that answer: where a list opened, and which lines ended up inside the text
 * of a paragraph instead.
 *
 * <p>Reading the answer beats deriving it. A rule that walks the lines upward can say why markup
 * looks wrong, but only the parse says whether the renderer agreed, and the two part company more
 * often than the rules assumed: a deeper list written under a continuation paragraph with a blank
 * line between them renders correctly, while the same list written without the blank line does not.
 *
 * <p>The lines of a verse block are left out of both readings. A verse block shows the lines its
 * author wrote, so a marker inside one is the text of the verse rather than a list the renderer
 * refused.
 *
 * @param honoured  the places a list item of the parsed document opens at
 * @param continued the places a paragraph carries in its text below the line it begins on
 * @param opened    the places a paragraph begins at
 */
public record SwallowedMarkup(
    Set<SourceSpan> honoured, Set<SourceSpan> continued, Set<SourceSpan> opened
) {

    /**
     * Copies every reading so that the answer stays the answer the parse gave.
     */
    public SwallowedMarkup {
        honoured = Set.copyOf(honoured);
        continued = Set.copyOf(continued);
        opened = Set.copyOf(opened);
    }

    /**
     * Reads what the renderer made of one document.
     *
     * @param document the parsed document to read
     * @param lines    the lines of that document, as the rule reading them already holds them
     * @return the reading, ready to answer for any line of the document
     */
    public static SwallowedMarkup of(Document document, Collection<StructureLine> lines) {
        Collection<SourceSpan> honoured = new HashSet<>();
        Collection<SourceSpan> continued = new HashSet<>();
        Collection<SourceSpan> opened = new HashSet<>();
        document.body().listItems().forEach(item -> honoured.add(item.span()));
        for (Paragraph paragraph : document.body().paragraphs()) {
            written(paragraph).ifPresent(honoured::add);
            opened.add(paragraph.span());
            continued.add(paragraph.span());
        }
        Set<LinePlace> shown = new VerseLines(lines).all();
        return new SwallowedMarkup(
            Set.copyOf(honoured), apart(continued, shown), apart(opened, shown)
        );
    }

    /**
     * Says whether the renderer swallowed the markup written on one line.
     *
     * @param line the line to ask about, which is written with a list marker
     * @return whether the parse opened no list item there and read the line as the continuation of a
     *         paragraph begun above it
     */
    public boolean swallowed(StructureLine line) {
        return this.honoured().stream().noneMatch(span -> opens(span, line))
            && this.continued().stream().anyMatch(span -> below(span, line));
    }

    /**
     * Says whether the renderer read one line as text rather than as a continuation marker.
     *
     * @param line the line to ask about, which holds a single plus sign
     * @return whether a paragraph of the parsed document begins on that line, which a continuation
     *         marker the renderer honoured never does
     */
    public boolean literal(StructureLine line) {
        return this.opened().stream().anyMatch(span -> opens(span, line));
    }

    /*
     * The item a paragraph is the line of. A cell of a table holds a document of its own, which the
     * walk of the parsed tree does not descend into, so an item written in a cell is named by the
     * paragraph written on its line rather than by the items of the document.
     */
    private static Optional<SourceSpan> written(Paragraph paragraph) {
        return paragraph.listItem()
            .map(ListItem::span)
            .filter(item -> item.path().equals(paragraph.span().path()))
            .filter(item -> item.startLine() == paragraph.span().startLine());
    }

    private static boolean opens(SourceSpan span, StructureLine line) {
        return span.path().equals(line.written().path()) && span.startLine() == line.written().number()
            && span.startColumn() == firstColumn(line);
    }

    private static boolean below(SourceSpan span, StructureLine line) {
        int number = line.written().number();
        boolean inside = number > span.startLine() && number <= span.endLine();
        boolean beforeEnd = number != span.endLine() || firstColumn(line) <= span.endColumn();
        return span.path().equals(line.written().path()) && inside && beforeEnd;
    }

    private static int firstColumn(StructureLine line) {
        String text = line.written().text();
        return text.length() - text.stripLeading().length() + 1;
    }

    private static Set<SourceSpan> apart(Collection<SourceSpan> read, Collection<LinePlace> shown) {
        return read.stream().filter(span -> !shown.contains(LinePlace.opening(span)))
            .collect(Collectors.toUnmodifiableSet());
    }
}
