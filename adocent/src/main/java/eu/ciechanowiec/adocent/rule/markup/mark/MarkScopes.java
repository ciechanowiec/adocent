package eu.ciechanowiec.adocent.rule.markup.mark;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.ParagraphLocation;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.util.List;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The stretches of a document inside which Asciidoctor pairs formatting marks.
 *
 * <p>Asciidoctor pairs the marks of each paragraph, list item and table cell apart from every other one.
 * The document is therefore given as one text in which a line feed ends each of them, and a vertical tab
 * joins the lines of a paragraph written over several. A pattern that doesn't read past a line feed then
 * pairs no mark with one of another paragraph, item or cell.
 *
 * @param source the lines of the document as written
 * @param joined the numbers of the lines whose paragraph goes on in the next line
 * @param bounds the offsets of the characters right before the text of a table cell
 */
record MarkScopes(DocumentSource source, Set<Integer> joined, Set<Integer> bounds) {

    private static final char END = '\n';

    /*
     * The vertical tab, which is whitespace to a pattern and yet ends no line.
     */
    private static final char JOINT = 11;

    /**
     * Copies the line numbers and the offsets.
     */
    MarkScopes {
        joined = Set.copyOf(joined);
        bounds = Set.copyOf(bounds);
    }

    /**
     * Reads the paragraphs, list items and table cells of a document.
     *
     * @param parsed the document to read
     */
    MarkScopes(ParsedDocument parsed) {
        this(
            parsed.document().source(), joinedIn(parsed.document().body().paragraphs()),
            boundsIn(parsed.document().source(), parsed.document().body().paragraphs())
        );
    }

    private static Set<Integer> joinedIn(List<Paragraph> paragraphs) {
        return paragraphs.stream().map(Paragraph::location).flatMap(
            location -> IntStream.range(location.position(), location.position() + location.lineCount() - 1).boxed()
        ).collect(Collectors.toUnmodifiableSet());
    }

    /*
     * The parsed cells are read rather than a separator, because a table may choose its own.
     */
    private static Set<Integer> boundsIn(DocumentSource source, List<Paragraph> paragraphs) {
        return paragraphs.stream().filter(paragraph -> paragraph.cell().isPresent()).map(Paragraph::location)
            .filter(location -> location.span().startColumn() > 1)
            .map(location -> before(source, location)).collect(Collectors.toUnmodifiableSet());
    }

    private static int before(DocumentSource source, ParagraphLocation location) {
        int start = source.offset(location.position()) + location.span().startColumn() - 1;
        return start - 1;
    }

    /**
     * Joins one view of the document, whose offsets are those of the text of the source.
     *
     * @param view the view of the line with the given number, as long as the line
     * @return the text of the view with a line feed at the end of each paragraph, list item and table cell
     */
    String text(IntFunction<String> view) {
        StringBuilder text = new StringBuilder(
            IntStream.rangeClosed(1, this.source().count())
                .mapToObj(number -> view.apply(number) + (this.joined().contains(number) ? JOINT : END))
                .collect(Collectors.joining())
        );
        this.bounds().forEach(at -> text.setCharAt(at, END));
        return text.toString();
    }

    /**
     * Finds the span whose closing mark ends at an offset.
     *
     * @param mark the mark that holds the span
     * @param end  the offset in the joined text just past the closing mark
     * @return the span on the line that holds its closing mark
     */
    OpenSpan ending(String mark, int end) {
        int number = this.source().lineAt(end);
        return new OpenSpan(this.source().at(number), mark, end - this.source().offset(number));
    }
}
