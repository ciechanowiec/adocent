package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.rule.markup.ParagraphHeaders;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.asciidoctor.ast.ListItem;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.ast.Table;

/**
 * Standalone bold headers owned by native ordered items, marked in each fresh export tree.
 *
 * <p>Complete native source text preserves absorbed body text and include boundaries. Export cursors
 * can point to an include directive instead of its content, so eligibility reads the item's actual
 * text and ownership rather than depending on those cursors.
 */
record ParagraphHeaderTree() {

    private static final String ORDERED = "olist";

    void mark(StructuralNode node) {
        if (node instanceof ListItem item && header(item)) {
            node.setAttribute("adocent-paragraph-header", "", true);
        }
        node.getBlocks().forEach(this::mark);
        if (node instanceof Table table) {
            Stream.of(table.getHeader(), table.getBody(), table.getFooter()).flatMap(List::stream)
                .flatMap(row -> row.getCells().stream())
                .flatMap(cell -> Optional.ofNullable(cell.getInnerDocument()).stream()).forEach(this::mark);
        }
    }

    private static boolean header(ListItem item) {
        return !item.getBlocks().isEmpty() && ORDERED.equals(item.getParent().getContext())
            && ParagraphHeaders.standalone(item.getSource());
    }
}
