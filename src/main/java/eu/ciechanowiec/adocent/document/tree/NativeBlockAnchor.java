package eu.ciechanowiec.adocent.document.tree;

import eu.ciechanowiec.adocent.document.inline.AnchorDeclaration;
import eu.ciechanowiec.adocent.document.inline.AnchorDeclarations;
import eu.ciechanowiec.adocent.document.line.SourceContext;
import eu.ciechanowiec.adocent.document.prose.ProseContext;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.parse.BlockAnchor;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.ast.Table;

/**
 * A supported block's standalone anchor within its contiguous source metadata.
 *
 * @param node    the already parsed native block
 * @param context the source context of this native occurrence
 * @param lines   what every line of the document is, swept once for the whole document
 */
record NativeBlockAnchor(StructuralNode node, ProseContext context, List<SourceContext> lines) {

    private static final Pattern METADATA = Pattern.compile("(?:\\.[^\\s.].*|\\[.*])");

    private static final Set<String> VERBATIM = Set.of("literal", "listing");

    NativeBlockAnchor {
        lines = List.copyOf(lines);
    }

    Optional<BlockAnchor> attached() {
        return Optional.ofNullable(this.node().getId()).filter(_ -> this.supported()).flatMap(this::declared);
    }

    private boolean supported() {
        return this.node() instanceof Table || "image".equals(this.node().getContext())
            || this.titledVerbatim()
            || new VisualContext(this.node(), this.context(), this.lines()).diagram().isPresent();
    }

    private boolean titledVerbatim() {
        return VERBATIM.contains(this.node().getContext())
            && Optional.ofNullable(this.node().getTitle()).filter(title -> !title.isBlank()).isPresent();
    }

    private Optional<BlockAnchor> declared(String identifier) {
        return SourceRecords.position(this.node()).stream()
            .flatMapToInt(position -> IntStream.range(1, position).map(distance -> position - distance))
            .takeWhile(this::metadata).boxed()
            .filter(position -> this.declares(position, identifier))
            .findFirst().map(position -> new BlockAnchor(identifier, position));
    }

    private boolean metadata(int position) {
        return METADATA.matcher(this.context().spans().source().at(position).text().strip()).matches();
    }

    private boolean declares(int position, String identifier) {
        SourceLine line = this.context().spans().source().at(position);
        return new AnchorDeclarations(line).all().stream()
            .filter(AnchorDeclaration::declared)
            .filter(declaration -> declaration.identifier().equals(identifier))
            .anyMatch(
                declaration -> line.text().substring(0, declaration.span().startColumn() - 1).isBlank()
                    && line.text().substring(declaration.span().endColumn()).isBlank()
            );
    }
}
