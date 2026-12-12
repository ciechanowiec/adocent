package eu.ciechanowiec.adocent.convert.docx.writer.content;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Body;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Bookmark;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Blocks kept together under one identifier, such as a formal paragraph.
 *
 * <p>The blocks are written as they are, inside the bookmark of the identifier where there is one.
 *
 * @param identity the identifier of the blocks, or nothing when they carry none
 * @param blocks   the blocks
 */
public record Division(Optional<String> identity, List<Block> blocks) implements Block {

    /**
     * Copies the blocks so that the division holds what it was given and nothing reaches them after.
     */
    public Division {
        blocks = List.copyOf(blocks);
    }

    @Override
    public void written(Body body) {
        Bookmark.around(this.identity(), body, inner -> inner.written(this.blocks()));
    }

    @Override
    public String text() {
        return this.blocks().stream().map(Block::text).collect(Collectors.joining());
    }
}
