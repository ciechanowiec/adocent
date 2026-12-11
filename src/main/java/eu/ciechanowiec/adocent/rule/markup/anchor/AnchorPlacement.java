package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.document.bibliography.SourcesSection;
import eu.ciechanowiec.adocent.document.inline.AnchorDeclaration;
import eu.ciechanowiec.adocent.document.inline.AnchorDeclarations;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.message.MarkupAnchorMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupLine;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * Direct source placement of canonical anchors, independent of the native parser's permissive attachment.
 *
 * @param parsed the parsed input
 */
record AnchorPlacement(ParsedDocument parsed) {

    /**
     * Reports anchors outside their section heading, table or figure metadata, or inline text.
     *
     * @return placement defects at declaration openings
     */
    List<Finding> findings() {
        List<MarkupLine> lines = new MarkupReading(this.parsed()).lines();
        Optional<Integer> bibliography = new SourcesSection(this.parsed()).anchorPosition();
        String message = WordingCatalog.carried().text(
            MarkupAnchorMessage.PLACEMENT, this.parsed().document().language()
        );
        return IntStream.range(0, lines.size()).filter(
            index -> bibliography.filter(position -> position == index + 1).isEmpty()
        ).filter(index -> lines.get(index).prose()).boxed().flatMap(
            index -> MarkupAnchors.on(lines.get(index)).filter(anchor -> !anchor.noncanonicalForm())
                .filter(AnchorMark::resolves).filter(anchor -> !anchor.labeled())
                .filter(anchor -> !this.direct(anchor, index + 1))
                .map(anchor -> new Finding(anchor.span(), message, Optional.empty()))
        ).toList();
    }

    private boolean direct(AnchorMark anchor, int position) {
        if (standalone(anchor.line())) {
            return this.parsed().facts().headings().stream()
                .anyMatch(
                    heading -> heading.position() == position + 1
                        && heading.identifier().filter(anchor.id()::equals).isPresent()
                ) || this.parsed().facts().structure().anchors().stream().anyMatch(
                    attached -> attached.position() == position && attached.identifier().equals(anchor.id())
                );
        }
        return new AnchorDeclarations(anchor.line().written()).all().stream()
            .filter(declaration -> declaration.span().startColumn() == anchor.column())
            .anyMatch(declaration -> textFollows(anchor.line().text(), declaration.span().endColumn()));
    }

    /**
     * Says whether a line holds nothing but an anchor.
     *
     * <p>An anchor that stands alone on a line anchors whatever follows it, which is how a section is
     * anchored: the anchor goes on the line above the heading.
     *
     * @param line the line to read
     * @return whether the line is written as an anchor and nothing else
     */
    private static boolean standalone(MarkupLine line) {
        String written = line.codeMasked();
        return new AnchorDeclarations(line.written(), written).all().stream()
            .filter(AnchorDeclaration::declared)
            .anyMatch(
                declaration -> written.substring(0, declaration.span().startColumn() - 1).isBlank()
                    && written.substring(declaration.span().endColumn()).isBlank()
            );
    }

    private static boolean textFollows(String text, int end) {
        return end < text.length() && !Character.isWhitespace(text.charAt(end));
    }
}
