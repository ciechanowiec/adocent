package eu.ciechanowiec.adocent.convert.tree;

import eu.ciechanowiec.adocent.rule.markup.inline.ParagraphHeaders;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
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
@UtilityClass
final class ParagraphHeaderTree {

    private static final String ORDERED = "olist";

    static void mark(StructuralNode node) {
        if (node instanceof ListItem item && header(item)) {
            node.setAttribute("adocent-paragraph-header", "", true);
        }
        node.getBlocks().forEach(ParagraphHeaderTree::mark);
        if (node instanceof Table table) {
            Stream.of(table.getHeader(), table.getBody(), table.getFooter()).flatMap(List::stream)
                .flatMap(row -> row.getCells().stream())
                .flatMap(cell -> Optional.ofNullable(cell.getInnerDocument()).stream()).forEach(
                    ParagraphHeaderTree::mark
                );
        }
    }

    private static boolean header(ListItem item) {
        return !item.getBlocks().isEmpty() && ORDERED.equals(item.getParent().getContext())
            && ParagraphHeaders.standalone(item.getSource());
    }
}
