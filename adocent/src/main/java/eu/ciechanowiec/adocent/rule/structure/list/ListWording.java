package eu.ciechanowiec.adocent.rule.structure.list;

import eu.ciechanowiec.adocent.document.inline.FootnoteMarkup;
import eu.ciechanowiec.adocent.document.line.QuotationLines;
import eu.ciechanowiec.adocent.document.prose.SentenceBoundaries;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.parse.ListMember;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.structure.reading.LinePlace;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The author-written portion of list items, with quotations and inline examples left intact.
 *
 * @param parsed the document owning the items
 */
record ListWording(ParsedDocument parsed) {

    private static final Pattern QUOTED = Pattern.compile("\"[^\"\\n]*\"|\\x{201C}[^\\x{201D}\\n]*\\x{201D}");

    private static final Pattern LINK = Pattern.compile(
        "^(?:(?:https?|ftp|mailto|link|xref):[^\\s\\[]+\\[[^]\\n]*]|<<[^>\\n]+>>)[,.;]?$"
    );

    private static final Pattern CLOSING_MARKUP = Pattern.compile("[*_]+$");

    private static final Set<String> PRESENTATIONS = Set.of("table", "image", "listing", "literal");

    private static final String QUOTATION = "quote";

    /**
     * Recognizes the native attached block kinds that permit a prose introduction to end in a colon.
     *
     * @param member the item whose direct child blocks supply the evidence
     * @return whether its first attached block is a presentation
     */
    static boolean introducesPresentation(ListMember member) {
        return member.blockKinds().stream().findFirst().filter(PRESENTATIONS::contains).isPresent();
    }

    /**
     * Recognizes a presentation or a native quote block attached to an item, which a colon ending the item introduces.
     *
     * @param member the item whose direct child blocks supply the evidence
     * @return whether its first attached block is a presentation or a quotation
     */
    static boolean introducesAttachment(ListMember member) {
        return introducesPresentation(member)
            || member.blockKinds().stream().findFirst().filter(QUOTATION::equals).isPresent();
    }

    /**
     * Recognizes wording that is only one link or cross-reference, with at most a closing mark.
     *
     * @param raw the source text of an item, stripped
     * @return whether the link is the item's whole wording
     */
    static boolean linkOnly(String raw) {
        return LINK.matcher(raw).matches();
    }

    /**
     * Recognizes wording that ends with a colon, also inside a closing bold or italic mark.
     *
     * @param wording the author wording of an item or introduction
     * @return whether the wording ends with a colon
     */
    static boolean colonEnded(String wording) {
        return CLOSING_MARKUP.matcher(wording.strip()).replaceFirst("").endsWith(":");
    }

    /**
     * Leaves the capitalization of an opening literal or formatted label to its own spelling.
     *
     * @param paragraph the item whose first element is inspected
     * @return wording eligible for the initial-capital check
     */
    String initial(Paragraph paragraph) {
        String raw = paragraph.text().strip();
        return raw.matches("(?s)^[`+_*\"\\x{201C}].*") ? "" : this.of(paragraph);
    }

    /**
     * Says whether an item actually introduces a nested parsed group.
     *
     * @param member the item to inspect
     * @return whether a nested group's introduction belongs to the item's own wording
     */
    boolean nested(ListMember member) {
        return new ListRuns(this.parsed()).all().stream().flatMap(group -> group.parent().stream())
            .anyMatch(member::sameItem);
    }

    /**
     * Gives the prose attached to an item, without quotations and without the titles of attached blocks.
     *
     * @param item the item whose continuations are read
     * @return the wording of each attached paragraph, in source order
     */
    Stream<String> attached(Paragraph item) {
        Set<LinePlace> quoted = this.quoted();
        return item.continuations().stream().filter(paragraph -> !paragraph.blockTitle())
            .filter(paragraph -> !quoted.contains(LinePlace.opening(paragraph.span()))).map(this::of);
    }

    private Set<LinePlace> quoted() {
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
        String text = new AuthorWording(this.parsed()).inline(FootnoteMarkup.blanked(paragraph.text()));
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
        return SentenceBoundaries.in(this.of(paragraph), this.document().language()).stream()
            .filter(piece -> !piece.isBlank()).count();
    }

    private Document document() {
        return this.parsed().document();
    }
}
