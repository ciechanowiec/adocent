package eu.ciechanowiec.adocent.document.tree;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import eu.ciechanowiec.adocent.document.line.NodeSpan;
import eu.ciechanowiec.adocent.facts.parse.MarkedAbstract;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.asciidoctor.ast.Section;
import org.asciidoctor.ast.StructuralNode;

/**
 * Natively marked abstracts and whether each one opens the document, from the existing parse.
 *
 * <p>The walk follows the document, its preamble and its sections in native order and nothing else,
 * so an abstract style inside an example, a sidebar, an open block or a table cell marks no abstract
 * of the document. A section heading, a paragraph, an ordered or unordered list and an earlier marked
 * abstract each come before whatever follows them. The document title, attribute entries, comments and
 * inactive conditional content are no blocks at all, and every other block, such as a passthrough, a
 * table or a description list, is left unassessed, so it never decides that an abstract does not open
 * the document.
 *
 * @param root the parsed outer document
 */
@SuppressFBWarnings(
    justification = "The root is the live node of the parsed document, which readers walk in place and none can copy",
    value = "EI_EXPOSE_REP"
)
public record NativeAbstracts(StructuralNode root) {

    private static final String STYLE = "abstract";

    private static final Set<String> CONTAINERS = Set.of("section", "preamble");

    private static final Set<String> CONTENT = Set.of("paragraph", "olist", "ulist");

    /**
     * Reads every marked abstract of the document.
     *
     * @return the abstracts in native document order
     */
    public List<MarkedAbstract> all() {
        Collection<MarkedAbstract> found = new ArrayList<>();
        walk(this.root(), found, false);
        return List.copyOf(found);
    }

    private static boolean walk(StructuralNode parent, Collection<MarkedAbstract> found, boolean preceded) {
        boolean before = preceded;
        for (StructuralNode child : parent.getBlocks()) {
            before = visit(child, found, before);
        }
        return before;
    }

    private static boolean visit(StructuralNode node, Collection<MarkedAbstract> found, boolean preceded) {
        String context = node.getContext();
        boolean section = "section".equals(context);
        boolean marked = marked(node, section);
        if (marked) {
            found.add(new MarkedAbstract(NodeSpan.reportedLine(node), !preceded));
        }
        return CONTAINERS.contains(context) ? walk(node, found, preceded || section)
            : preceded || marked || CONTENT.contains(context);
    }

    private static boolean marked(StructuralNode node, boolean section) {
        if (section) {
            return node instanceof Section special && STYLE.equals(special.getSectionName());
        }
        return STYLE.equals(node.getStyle());
    }
}
