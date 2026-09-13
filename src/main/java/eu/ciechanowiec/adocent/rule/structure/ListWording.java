package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Paragraph;
import eu.ciechanowiec.adocent.document.QuotationLines;
import eu.ciechanowiec.adocent.document.SpanText;
import eu.ciechanowiec.adocent.document.WordedSpan;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.languagetool.Languages;

/**
 * The author-written portion of list items, with quotations and inline examples left intact.
 *
 * @param document      the parsed document that owns the items
 * @param introductions the source lines introducing nested groups
 */
record ListWording(Document document, Set<LinePlace> introductions) {

    private static final Pattern QUOTED = Pattern.compile("\"[^\"\\n]*\"|\\x{201C}[^\\x{201D}\\n]*\\x{201D}");

    ListWording {
        introductions = Set.copyOf(introductions);
    }

    @Override
    public Set<LinePlace> introductions() {
        return Set.copyOf(this.introductions);
    }

    /**
     * Leaves the capitalization of an opening literal or formatted label to its own spelling.
     *
     * @param paragraph the item whose first element is inspected
     * @return wording eligible for the initial-capital check
     */
    String initial(Paragraph paragraph) {
        String raw = new SpanText(this.document().source()).of(paragraph.span()).strip();
        return raw.matches("(?s)^[`+_*\"\\x{201C}].*") ? "" : this.of(paragraph);
    }

    /**
     * Says whether an item actually introduces a nested parsed group.
     *
     * @param paragraph the item to inspect
     * @return whether a nested group's introduction belongs to the item's own wording
     */
    boolean nested(Paragraph paragraph) {
        return this.introductions().stream().anyMatch(
            line -> line.path().equals(paragraph.span().path())
                && line.number() >= paragraph.span().startLine()
                && line.number() <= paragraph.span().endLine()
        );
    }

    /**
     * Gives the locations of quotation blocks that the fragment rule does not rewrite.
     *
     * @return the first-line identities of every quoted source line
     */
    Set<LinePlace> quoted() {
        return new QuotationLines(this.document().source()).lines().stream()
            .map(index -> LinePlace.of(this.document().source().at(index)))
            .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Reads one item without citation content, literal tokens, or quoted labels.
     *
     * @param paragraph the item's header or continuation
     * @return its wording, preserving character positions
     */
    String of(Paragraph paragraph) {
        String text = WordedSpan.of(this.document()).wording(paragraph.span());
        StringBuilder masked = new StringBuilder(text);
        QUOTED.matcher(text).results().forEach(
            match -> masked.replace(
                match.start(), match.end(), " ".repeat(match.end() - match.start())
            )
        );
        return masked.toString();
    }

    /**
     * Counts sentence boundaries using the tokenizer already used by document parsing.
     *
     * @param paragraph the item to inspect
     * @return the number of nonempty sentence pieces
     */
    long sentences(Paragraph paragraph) {
        return Languages.getLanguageForShortCode(this.document().language().label())
            .getSentenceTokenizer().tokenize(this.of(paragraph)).stream()
            .filter(piece -> !piece.isBlank()).count();
    }
}
