package eu.ciechanowiec.adocent.convert.docx.writer.content;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Body;
import eu.ciechanowiec.adocent.convert.docx.writer.look.ParagraphStyle;
import java.util.List;
import java.util.stream.Collectors;

/**
 * A block quotation, such as an abstract written in the body.
 *
 * <p>The paragraphs of the quotation are set in the block text style. The quotation is not a
 * paragraph, so it opens a passage and the paragraph after it is a first paragraph.
 *
 * @param blocks the blocks of the quotation
 */
public record Blockquote(List<Block> blocks) implements Block {

    /**
     * Copies the blocks so that the quotation holds what it was given and nothing reaches them after.
     */
    public Blockquote {
        blocks = List.copyOf(blocks);
    }

    @Override
    public void written(Body body) {
        body.styled(ParagraphStyle.QUOTATION).written(this.blocks());
        body.writing().passageOpened();
    }

    @Override
    public String text() {
        return this.blocks().stream().map(Block::text).collect(Collectors.joining());
    }
}
