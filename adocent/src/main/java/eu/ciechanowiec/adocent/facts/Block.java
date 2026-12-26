package eu.ciechanowiec.adocent.facts;

import java.util.List;
import java.util.Optional;

/**
 * A verbatim block of the document, held exactly as its author wrote it.
 *
 * <p>Nothing inside a verbatim block is prose, so the lines are kept as written rather than filled
 * in or folded. Literal and listing kinds describe their native syntax, not whether their content
 * is a drawing.
 *
 * @param kind        whether the block is a listing block or a literal one
 * @param languageTag the language the block declares its content is written in, when it declares one
 * @param lines       the lines inside the block, in the order they are written
 * @param span        the place in the sources the block was written at
 */
public record Block(
    BlockKind kind, Optional<String> languageTag, List<String> lines, SourceSpan span
) implements DocumentElement {

    /**
     * Copies the lines so that the block stays the block it was read as.
     */
    public Block {
        lines = List.copyOf(lines);
    }

    @Override
    public List<String> lines() {
        return List.copyOf(this.lines);
    }
}
