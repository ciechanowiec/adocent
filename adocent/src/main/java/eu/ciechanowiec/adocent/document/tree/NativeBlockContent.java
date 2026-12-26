package eu.ciechanowiec.adocent.document.tree;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.NativeContent;
import java.util.Optional;
import java.util.stream.Stream;
import org.asciidoctor.ast.Block;
import org.asciidoctor.ast.ContentNode;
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
            .map(
                block -> new NativeContent(
                    block.getSource(), block.getSubstitutions(), Optional.ofNullable(block.getTitle()),
                    textLanguage(block)
                )
            );
    }

    private static Optional<Language> textLanguage(ContentNode node) {
        return Stream.of(Language.values()).filter(language -> node.hasRole("lang-" + language.label()))
            .findFirst().or(
                () -> Optional.ofNullable(node.getParent()).flatMap(NativeBlockContent::textLanguage)
            );
    }
}
