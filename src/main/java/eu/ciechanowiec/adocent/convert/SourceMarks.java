package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.asciidoctor.ast.Cell;
import org.asciidoctor.ast.Cursor;
import org.asciidoctor.ast.Document;
import org.asciidoctor.ast.Row;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.ast.Table;
import org.asciidoctor.extension.Treeprocessor;

/**
 * The marks a preview rendering carries on its blocks, written before the export preparation runs.
 *
 * <p>Every block the parser located in a file is given a role naming the position of its mark, and
 * the mark records the file and the line the block starts at. Every cell of a table is marked as
 * well, so a change to one row is drawn beside that row rather than the whole table. Marking comes first, ahead of the
 * preparation every export makes, because that preparation leaves sections out of the rendering. A
 * finding written in a section left out then still belongs to a mark, and the page reading the marks
 * knows the block it belongs to isn't there rather than pinning the finding on the block before it.
 *
 * <p>The marks are read after the conversion that ran this processor, which is the only moment they
 * exist, so they are held in a reference the processor sets once for the one conversion it serves.
 */
final class SourceMarks extends Treeprocessor {

    /*
     * The two nodes the parser makes up rather than reads from a line: the document itself and the
     * preamble standing in for the blocks above the first section.
     */
    private static final Set<String> UNWRITTEN = Set.of("document", "preamble");

    /*
     * The prefix of the role a marked block carries, followed by the position of its mark, which the
     * page showing a preview reads the marks by.
     */
    private static final String ROLE_PREFIX = "adocent-mark-";

    /*
     * The converter writes no role of a cell, but it writes the horizontal alignment of a cell into
     * the class of the cell, so a cell carries its mark there.
     */
    private static final String CELL_ALIGNMENT = "halign";

    private final ProjectRepository repository;

    private final Treeprocessor preparation;

    private final AtomicReference<List<PreviewMark>> stamped;

    /**
     * Marks the blocks of one preview rendering and then prepares it as an export.
     *
     * @param repository  the project repository, whose root a mark names its file relative to
     * @param preparation the preparation every HTML export makes, run after the marking
     */
    SourceMarks(ProjectRepository repository, Treeprocessor preparation) {
        this.repository = repository;
        this.preparation = preparation;
        this.stamped = new AtomicReference<>(List.of());
    }

    @Override
    public Document process(Document document) {
        IncludedTail tails = new IncludedTail(this.repository);
        List<Located> located = flattened(document)
            .flatMap(node -> this.located(node, tails).stream())
            .toList();
        this.stamped.set(
            IntStream.range(0, located.size()).mapToObj(position -> located.get(position).stamped(position)).toList()
        );
        return this.preparation.process(document);
    }

    /**
     * Gives the marks the conversion this processor served wrote.
     *
     * @return the source location of each marked block, in the order the marks number them
     */
    List<PreviewMark> marks() {
        return Objects.requireNonNull(this.stamped.get());
    }

    private static Stream<StructuralNode> flattened(StructuralNode node) {
        return Stream.of(Stream.of(node), cells(node), node.getBlocks().stream().flatMap(SourceMarks::flattened))
            .flatMap(nodes -> nodes);
    }

    private static Stream<StructuralNode> cells(StructuralNode node) {
        return node instanceof Table table
            ? Stream.of(table.getHeader(), table.getBody(), table.getFooter())
                .flatMap(List::stream)
                .map(Row::getCells)
                .flatMap(List::stream)
                .map(StructuralNode.class::cast)
            : Stream.empty();
    }

    private Optional<Located> located(StructuralNode node, IncludedTail tails) {
        Optional<Cursor> location = Optional.ofNullable(node.getSourceLocation())
            .filter(_ -> !UNWRITTEN.contains(node.getContext()));
        return location.flatMap(
            cursor -> Optional.ofNullable(cursor.getFile())
                .map(file -> Path.of(file).toAbsolutePath().normalize())
                .map(file -> this.marked(node, tails, file, cursor.getLineNumber()))
        );
    }

    private Located marked(StructuralNode node, IncludedTail tails, Path file, int line) {
        return new Located(node, tails.marked(node, file, line));
    }

    /*
     * A block together with the mark it is about to carry.
     */
    private record Located(StructuralNode node, PreviewMark mark) {

        PreviewMark stamped(int position) {
            String role = ROLE_PREFIX + position;
            if (this.node() instanceof Cell cell) {
                cell.setAttribute(CELL_ALIGNMENT, cell.getAttribute(CELL_ALIGNMENT) + " " + role, true);
            } else {
                this.node().addRole(role);
            }
            return this.mark();
        }
    }
}
