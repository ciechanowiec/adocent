package eu.ciechanowiec.adocent.rule.markup.inline;

import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.ListGroup;
import eu.ciechanowiec.adocent.facts.parse.ListMember;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupLine;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * Headers owned by native ordered items with an attached body or nested children.
 *
 * @param parsed the parsed document
 */
public record ParagraphHeaders(ParsedDocument parsed) {

    private static final Pattern HEADER = Pattern.compile(
        "^(?:\\[\\[[^]]*]]|\\[#[^]]*])?\\s*(\\*{1,2})([^*]+)\\1\\s*$"
    );

    private static final int WORDS = 2;

    /**
     * Recognizes standalone bold wording in a native item's complete source text.
     *
     * @param text the native item's complete source text
     * @return whether the text occupies one line and consists entirely of a bold header
     */
    public static boolean standalone(String text) {
        return text.lines().count() == 1 && HEADER.matcher(delimiters(text)).matches();
    }

    /**
     * Gives headers that stand alone on a real item's physical source line.
     *
     * @return the structurally owned bold headers
     */
    List<ParagraphHeader> all() {
        return this.parsed().facts().structure().lists().stream()
            .filter(ListGroup::ordered).flatMap(group -> group.items().stream()).filter(ListMember::attached)
            .flatMap(
                member -> member.item().header().stream()
                    .filter(paragraph -> paragraph.span().startLine() == paragraph.span().endLine())
                    .flatMap(paragraph -> this.header(paragraph, member.position()).stream())
            ).toList();
    }

    private Optional<ParagraphHeader> header(Paragraph paragraph, int position) {
        if (!standalone(paragraph.text())) {
            return Optional.empty();
        }
        String line = this.document().source().at(position).text();
        SourceSpan span = paragraph.span();
        String text = line.substring(
            Math.min(span.startColumn() - 1, line.length()), Math.min(span.endColumn(), line.length())
        );
        return HEADER.matcher(delimiters(text)).results().findFirst().map(
            match -> placed(paragraph, match, position, text)
        );
    }

    private static String delimiters(String text) {
        String masked = MarkupLine.codeMasked(text);
        StringBuilder view = new StringBuilder(text);
        IntStream.range(0, text.length()).filter(index -> text.charAt(index) == '*' && masked.charAt(index) != '*')
            .forEach(index -> view.setCharAt(index, 'x'));
        return view.toString();
    }

    private static ParagraphHeader placed(Paragraph paragraph, MatchResult match, int position, String text) {
        SourceSpan span = paragraph.span();
        int opening = span.startColumn() + match.start(1);
        int column = span.startColumn() + match.start(WORDS);
        return new ParagraphHeader(
            text.substring(match.start(WORDS), match.end(WORDS)).stripTrailing(),
            new SourceSpan(
                span.path(), span.startLine(), opening, span.startLine(), span.startColumn() + match.end() - 1
            ), column, position
        );
    }

    private Document document() {
        return this.parsed().document();
    }
}
