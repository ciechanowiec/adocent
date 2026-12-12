package eu.ciechanowiec.adocent.convert.docx.writer;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Body;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Bookmark;
import eu.ciechanowiec.adocent.convert.docx.writer.content.Heading;
import java.util.List;
import java.util.stream.Collectors;

/**
 * One section of the document: its heading and every block up to the next heading of the same or an
 * outer level.
 *
 * <p>A section whose heading carries an identifier is written inside the bookmark of that identifier,
 * which is numbered once the whole section is written, so the sections inside it are numbered first.
 *
 * @param heading the heading of the section
 * @param blocks  the blocks after the heading, the sections nested inside it among them
 */
record Section(Heading heading, List<Block> blocks) implements Block {

    /**
     * Copies the blocks so that the section holds what it was given and nothing reaches them after.
     */
    Section {
        blocks = List.copyOf(blocks);
    }

    @Override
    public void written(Body body) {
        Bookmark.around(
            this.heading().identity(), body, inner -> {
                this.heading().written(inner);
                inner.written(this.blocks());
            }
        );
    }

    @Override
    public String text() {
        return this.heading().text() + this.blocks().stream().map(Block::text).collect(Collectors.joining());
    }
}
