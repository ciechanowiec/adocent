package eu.ciechanowiec.adocent.api;

import java.util.List;
import java.util.Optional;

/**
 * A verbatim block of the document, held exactly as its author wrote it.
 *
 * <p>Nothing inside a verbatim block is prose, so the lines are kept as written rather than filled
 * in or folded. Literal and listing kinds describe their native syntax, not whether their content
 * is a drawing. Additional origin facts retain assessed occurrence and drawing identity.
 *
 * @param kind        whether the block is a listing block or a literal one
 * @param languageTag the language the block declares its content is written in, when it declares one
 * @param lines       the lines inside the block, in the order they are written
 * @param span        the place in the sources the block was written at
 * @param origin      assessed native occurrence and drawing facts, absent for legacy construction
 */
public record Block(
    BlockKind kind, Optional<String> languageTag, List<String> lines, SourceSpan span, Optional<BlockOrigin> origin
) implements DocumentElement {

    /**
     * Copies the lines so that the block stays the block it was read as.
     */
    public Block {
        lines = List.copyOf(lines);
    }

    /**
     * Preserves construction without native occurrence or diagram evidence.
     *
     * @param kind        native block syntax
     * @param languageTag declared language
     * @param lines       original content
     * @param span        physical source location
     */
    public Block(BlockKind kind, Optional<String> languageTag, List<String> lines, SourceSpan span) {
        this(kind, languageTag, lines, span, Optional.empty());
    }

    @Override
    public List<String> lines() {
        return List.copyOf(this.lines);
    }
}
