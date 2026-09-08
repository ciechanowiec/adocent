package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Paragraph;
import eu.ciechanowiec.adocent.api.SourceSpan;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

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
record SwallowedMarkup(
    Set<LinePlace> honoured, Set<LinePlace> continued, Set<LinePlace> opened
) {

    /**
     * Copies every reading so that the answer stays the answer the parse gave.
     */
    SwallowedMarkup {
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
    static SwallowedMarkup of(Document document, Collection<StructureLine> lines) {
        Collection<LinePlace> honoured = new HashSet<>();
        Collection<LinePlace> continued = new HashSet<>();
        Collection<LinePlace> opened = new HashSet<>();
        document.body().listItems().forEach(item -> honoured.add(LinePlace.opening(item.span())));
        for (Paragraph paragraph : document.body().paragraphs()) {
            written(paragraph).ifPresent(honoured::add);
            opened.add(LinePlace.opening(paragraph.span()));
            continued.addAll(below(paragraph.span()));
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
    boolean swallowed(StructureLine line) {
        LinePlace at = LinePlace.of(line.written());
        return !this.honoured().contains(at) && this.continued().contains(at);
    }

    /**
     * Says whether the renderer read one line as text rather than as a continuation marker.
     *
     * @param line the line to ask about, which holds a single plus sign
     * @return whether a paragraph of the parsed document begins on that line, which a continuation
     *         marker the renderer honoured never does
     */
    boolean literal(StructureLine line) {
        return this.opened().contains(LinePlace.of(line.written()));
    }

    /*
     * The item a paragraph is the line of. A cell of a table holds a document of its own, which the
     * walk of the parsed tree does not descend into, so an item written in a cell is named by the
     * paragraph written on its line rather than by the items of the document.
     */
    private static Optional<LinePlace> written(Paragraph paragraph) {
        return paragraph.listItem()
            .filter(item -> item.span().startLine() == paragraph.span().startLine())
            .map(item -> LinePlace.opening(item.span()));
    }

    private static List<LinePlace> below(SourceSpan span) {
        Collection<LinePlace> found = new HashSet<>();
        for (int number = span.startLine() + 1; number <= span.endLine(); number += 1) {
            found.add(new LinePlace(span.path(), number));
        }
        return List.copyOf(found);
    }

    private static Set<LinePlace> apart(Collection<LinePlace> read, Collection<LinePlace> shown) {
        Collection<LinePlace> found = new HashSet<>(read);
        found.removeAll(shown);
        return Set.copyOf(found);
    }
}
