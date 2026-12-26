package eu.ciechanowiec.adocent.document.tree;

import eu.ciechanowiec.adocent.document.line.SourceContext;
import eu.ciechanowiec.adocent.document.prose.ProseContext;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.ImageAlternative;
import eu.ciechanowiec.adocent.facts.parse.NativeBlock;
import eu.ciechanowiec.adocent.facts.parse.NativeVisual;
import eu.ciechanowiec.adocent.facts.parse.VisualOrigin;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.asciidoctor.ast.StructuralNode;

/**
 * Native block-image and recognised-drawing facts from the document's existing parse.
 *
 * @param node    the native node being assessed
 * @param context original source ownership
 * @param lines   what every line of the document is, swept once for the whole document
 */
record NativeVisuals(StructuralNode node, ProseContext context, List<SourceContext> lines) {

    NativeVisuals {
        lines = List.copyOf(lines);
    }

    Optional<NativeVisual> read() {
        VisualContext ownership = new VisualContext(this.node(), this.context(), this.lines());
        return "image".equals(this.node().getContext()) ? this.image(ownership)
            : ownership.diagram().map(block -> this.diagram(block, ownership));
    }

    private Optional<NativeVisual> image(VisualContext ownership) {
        return SourceRecords.position(this.node()).filter(
            position -> position <= this.context().spans().source().count()
        ).flatMap(position -> this.imageAt(position, ownership));
    }

    private Optional<NativeVisual> imageAt(int position, VisualContext ownership) {
        SourceLine line = this.context().spans().source().at(position);
        int column = line.text().indexOf("image::") + 1;
        if (column == 0) {
            return Optional.empty();
        }
        SourceSpan span = new SourceSpan(line.path(), line.number(), column, line.number(), column);
        return Optional.of(
            new NativeVisual(
                new VisualOrigin(position, span, ownership.declaredFigure()), ownership.caption(),
                Optional.of(this.alternative(line, ownership)),
                Optional.of(this.asset())
            )
        );
    }

    private String asset() {
        String target = String.valueOf(this.node().getAttribute("target"));
        String directory = String.valueOf(this.node().getDocument().getAttribute("imagesdir", ""));
        // Path normalization does not read an asset, even when the author enables data-uri.
        return this.node().normalizeWebPath(target, directory, true);
    }

    private ImageAlternative alternative(SourceLine line, VisualContext ownership) {
        Map<String, Object> attributes = this.node().getAttributes();
        Optional<Boolean> authored = attributes.containsKey("default-alt")
            ? new ImageAltSource(line.text()).authored() : Optional.of(true);
        Optional<String> alt = authored.filter(Boolean::booleanValue)
            .flatMap(_ -> Optional.ofNullable(attributes.get("alt")).map(String::valueOf));
        return new ImageAlternative(alt, ownership.associatedProse(), ownership.decorative(), authored.isPresent());
    }

    private NativeVisual diagram(NativeBlock drawing, VisualContext ownership) {
        SourceSpan span = drawing.block().span();
        SourceSpan point = new SourceSpan(
            span.path(), span.startLine(), span.startColumn(), span.startLine(),
            span.startColumn()
        );
        return new NativeVisual(
            new VisualOrigin(drawing.origin().position(), point, true),
            ownership.caption(), Optional.empty(), Optional.empty()
        );
    }
}
