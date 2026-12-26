package eu.ciechanowiec.adocent.convert.tree;

import eu.ciechanowiec.adocent.document.inline.FootnoteMarkup;
import eu.ciechanowiec.adocent.document.inline.FootnoteOccurrence;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import eu.ciechanowiec.adocent.rule.citation.CitedFootnote;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.asciidoctor.ast.Block;
import org.asciidoctor.ast.Cell;
import org.asciidoctor.ast.DescriptionList;
import org.asciidoctor.ast.DescriptionListEntry;
import org.asciidoctor.ast.Document;
import org.asciidoctor.ast.ListItem;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.ast.Table;
import org.asciidoctor.extension.Treeprocessor;

/**
 * Citation display repair in a native conversion tree after its original includes are processed.
 *
 * <p>Only bodies recognized as source citations by the original analysis are eligible. Native
 * indentation and line wrapping may normalize whitespace. Quotation edits still address the actual
 * native source spans, and consume only the mandated closing-bracket escape.
 */
public final class CitationTree extends Treeprocessor {

    private static final String ASCIIDOC = "asciidoc";

    private static final String LITERAL = "literal";

    private static final Set<String> PROSE = Set.of("paragraph", "admonition", "quote", "verse");

    private final Set<String> bodies;

    private final LabeledReferences labels;

    private final InlinedFootnotes inlined;

    private final boolean expand;

    /**
     * Repairs the citation display for a route other than DOCX, keeping the footnotes collapsed.
     *
     * @param reading the citations the original analysis recognized
     */
    public CitationTree(CitationReading reading) {
        this(reading, false);
    }

    /**
     * Repairs the citation display, keeping the footnotes collapsed.
     *
     * @param reading the citations the original analysis recognized
     * @param docx    whether the tree is converted to DOCX, which labels the references and inlines the
     *                citation footnotes
     */
    public CitationTree(CitationReading reading, boolean docx) {
        this(reading, docx, false);
    }

    /**
     * Repairs the citation display.
     *
     * @param reading the citations the original analysis recognized
     * @param docx    whether the tree is converted to DOCX, which labels the references and inlines the
     *                citation footnotes
     * @param expand  whether the footnotes are expanded
     */
    public CitationTree(CitationReading reading, boolean docx, boolean expand) {
        this.expand = expand;
        List<CitedFootnote> citations = reading.citations();
        this.bodies = citations.stream().map(footnote -> normalized(footnote.body()))
            .collect(Collectors.toUnmodifiableSet());
        this.labels = docx ? LabeledReferences.of(reading.parsed().document().markup().bibliography())
            : new LabeledReferences(Map.of());
        this.inlined = InlinedFootnotes.of(
            docx ? citations.stream().collect(
                Collectors.toUnmodifiableMap(
                    footnote -> footnote, footnote -> new CitationText(footnote, this.labels).prepared()
                )
            ) : Map.of()
        );
    }

    @Override
    public Document process(Document document) {
        this.rewriteDocument(document, false);
        return document;
    }

    private void rewriteDocument(Document document, boolean quoted) {
        document.setAttribute("adocent-expand-footnotes", Boolean.toString(this.expand), true);
        this.rewrite(document, quoted);
    }

    private void rewrite(StructuralNode node, boolean withinQuote) {
        boolean quoted = quoted(node, withinQuote);
        this.rewriteSource(node, quoted);
        node.getBlocks().forEach(child -> this.rewrite(child, quoted));
        this.additional(node, quoted).forEach(child -> this.rewrite(child, quoted));
    }

    private void rewriteSource(StructuralNode node, boolean quoted) {
        if (node instanceof Block block && PROSE.contains(node.getContext())) {
            block.setSource(this.prepared(block.getSource(), quoted));
        } else {
            this.rewriteItem(node, quoted);
        }
    }

    private static boolean quoted(StructuralNode node, boolean withinQuote) {
        return withinQuote || "quote".equals(node.getContext()) || "verse".equals(node.getContext());
    }

    private void rewriteItem(StructuralNode node, boolean quoted) {
        if (node instanceof ListItem item) {
            item.setSource(this.prepared(item.getSource(), quoted));
        }
    }

    private Stream<StructuralNode> additional(StructuralNode node, boolean quoted) {
        if (node instanceof Table table) {
            return Stream.of(table.getHeader(), table.getBody(), table.getFooter())
                .flatMap(Collection::stream).flatMap(row -> row.getCells().stream()).map(
                    cell -> this.cell(cell, quoted)
                );
        }
        return node instanceof DescriptionList list
            ? list.getItems().stream().flatMap(CitationTree::description) : Stream.empty();
    }

    private StructuralNode cell(Cell cell, boolean quoted) {
        if (ASCIIDOC.equals(cell.getStyle())) {
            Optional.ofNullable(cell.getInnerDocument()).ifPresent(document -> this.rewriteDocument(document, quoted));
        } else if (!LITERAL.equals(cell.getStyle())) {
            cell.setSource(this.prepared(cell.getSource(), quoted));
        }
        return cell;
    }

    private static Stream<StructuralNode> description(DescriptionListEntry entry) {
        return Stream.concat(entry.getTerms().stream(), Optional.ofNullable(entry.getDescription()).stream());
    }

    private String prepared(String raw, boolean quoted) {
        StringBuilder built = new StringBuilder(raw);
        FootnoteMarkup.in(raw).stream().sorted(Comparator.comparingInt(FootnoteOccurrence::start).reversed())
            .forEach(occurrence -> this.replace(built, raw, occurrence));
        return quoted ? new ProtectedQuotations(built.toString()).prepared() : built.toString();
    }

    private void replace(StringBuilder built, String raw, FootnoteOccurrence occurrence) {
        String body = raw.substring(occurrence.bodyStart(), occurrence.end() - 1);
        if (this.bodies.contains(normalized(body))) {
            String prepared = new CitationText(body, occurrence.bodyStart(), this.labels)
                .prepared();
            built.replace(occurrence.bodyStart(), occurrence.end() - 1, prepared);
        } else {
            this.inlined.at(occurrence.identifier(), body).ifPresent(
                copied -> built.replace(occurrence.start(), occurrence.end(), copied)
            );
        }
    }

    private static String normalized(String text) {
        return text.replaceAll("\\s+", " ");
    }
}
