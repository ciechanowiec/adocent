package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.facts.NativeContent;
import java.util.Optional;
import org.asciidoctor.ast.Block;
import org.asciidoctor.ast.StructuralNode;

/**
 * The content one native verbatim node holds, read from the node rather than from the written lines.
 *
 * @param node the native node of the block
 */
record NativeBlockContent(StructuralNode node) {

    /**
     * Reads the content and the effective substitutions of the node.
     *
     * @return the native content, empty when the node is not a native block
     */
    Optional<NativeContent> read() {
        return Optional.of(this.node()).filter(Block.class::isInstance).map(Block.class::cast)
            .map(block -> new NativeContent(block.getSource(), block.getSubstitutions()));
    }
}
