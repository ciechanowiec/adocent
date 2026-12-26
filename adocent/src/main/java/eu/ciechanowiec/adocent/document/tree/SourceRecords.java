package eu.ciechanowiec.adocent.document.tree;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import eu.ciechanowiec.adocent.document.bibliography.Bibliography;
import eu.ciechanowiec.adocent.document.bibliography.BibliographyItem;
import eu.ciechanowiec.adocent.document.bibliography.BibliographyItems;
import eu.ciechanowiec.adocent.document.bibliography.SourcesSection;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.parse.SourceFields;
import eu.ciechanowiec.adocent.facts.parse.SourceRecord;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.asciidoctor.ast.ContentNode;
import org.asciidoctor.ast.Cursor;
import org.asciidoctor.ast.DescriptionList;
import org.asciidoctor.ast.StructuralNode;

/**
 * {@link Bibliography} ownership captured from the existing native parse before it leaves document assembly.
 *
 * @param source the expanded sources retaining each occurrence
 * @param root   the already parsed document root
 */
@SuppressFBWarnings(
    justification = "The root is the live node of the parsed document, which readers walk in place and none can copy",
    value = "EI_EXPOSE_REP"
)
public record SourceRecords(DocumentSource source, StructuralNode root) {

    private static final Set<String> OUTER = Set.of("document", "section", "preamble");

    private static final Set<String> LISTS = Set.of("olist", "ulist");

    /**
     * Discovers explicit native records and binds written candidates without borrowing adjacent fields.
     *
     * @return one ownership fact per candidate or explicit outer description list
     */
    public List<SourceRecord> all() {
        List<StructuralNode> nodes = new NodeTree(this.root()).all();
        Set<Integer> outer = Set.copyOf(new SourcesSection(this.source()).writtenPositions());
        return Stream.concat(
            new BibliographyItems(this.source()).all().stream().map(BibliographyItem::position),
            nodes.stream().filter(DescriptionList.class::isInstance).map(DescriptionList.class::cast)
                .filter(list -> list.hasRole("source-fields")).flatMap(SourceRecords::owner)
                .flatMap(node -> position(node).stream()).filter(outer::contains)
        ).distinct().sorted().map(position -> new SourceRecord(position, this.fields(position, nodes))).toList();
    }

    private Optional<SourceFields> fields(int position, List<StructuralNode> nodes) {
        List<StructuralNode> items = nodes.stream().filter(SourceRecords::outerItem)
            .filter(node -> position(node).filter(found -> found == position).isPresent()).toList();
        int end = nodes.stream().filter(SourceRecords::boundary).flatMap(node -> position(node).stream())
            .filter(found -> found > position).mapToInt(Integer::intValue).min().orElse(this.source().count() + 1);
        if (items.size() == 1) {
            return this.fields(items.getFirst(), new SourceRecordLines(this.source(), position, end));
        }
        return nodes.stream().filter(DescriptionList.class::isInstance).map(DescriptionList.class::cast)
            .filter(list -> list.hasRole("source-fields") && outerParent(list))
            .filter(list -> position(list).filter(found -> found == position).isPresent()).findFirst()
            .map(
                list -> new ParsedSourceFields(
                    this.source(), list, new SourceRecordLines(this.source(), position - 1, end)
                ).read()
            );
    }

    private Optional<SourceFields> fields(StructuralNode item, SourceRecordLines lines) {
        List<DescriptionList> lists = item.getBlocks().stream().filter(DescriptionList.class::isInstance)
            .map(DescriptionList.class::cast).toList();
        return lists.size() == 1 ? Optional.of(new ParsedSourceFields(this.source(), lists.getFirst(), lines).read())
            : Optional.empty();
    }

    private static boolean boundary(ContentNode node) {
        return outerItem(node) || outerParent(node);
    }

    private static Stream<StructuralNode> owner(DescriptionList list) {
        if (outerParent(list)) {
            return Stream.of(list);
        }
        return Optional.ofNullable(list.getParent()).filter(SourceRecords::outerItem)
            .filter(StructuralNode.class::isInstance).map(StructuralNode.class::cast).stream();
    }

    private static boolean outerParent(ContentNode node) {
        return Optional.ofNullable(node.getParent()).filter(parent -> OUTER.contains(parent.getContext())).isPresent();
    }

    private static boolean outerItem(ContentNode node) {
        return NodeTree.asItem(node).isPresent() && Optional.ofNullable(node.getParent())
            .filter(parent -> LISTS.contains(parent.getContext()))
            .flatMap(parent -> Optional.ofNullable(parent.getParent()))
            .filter(parent -> OUTER.contains(parent.getContext())).isPresent();
    }

    /**
     * Reads a native cursor without substituting a diagnostic fallback for absent evidence.
     *
     * @param node the node whose occurrence is needed
     * @return its positive expanded position, when the parser supplied one
     */
    static Optional<Integer> position(StructuralNode node) {
        return Optional.ofNullable(node.getSourceLocation()).map(Cursor::getLineNumber).filter(number -> number > 0);
    }
}
