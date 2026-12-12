package eu.ciechanowiec.adocent.convert.docx.writer;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.content.Heading;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import lombok.experimental.UtilityClass;

/**
 * The sections of a document, gathered from the sequence of its headings and blocks.
 *
 * <p>A section runs from its heading up to the next heading of the same or an outer level, so a
 * block written after a section in the source, such as the text of a colophon, belongs to the
 * section before it. When a part stands at level zero, every heading is moved one level further in,
 * so that the outermost level is the first.
 */
@UtilityClass
final class Sections {

    /**
     * Gathers the sections of a document.
     *
     * @param blocks the headings and blocks of the body, in order
     * @return the blocks of the body, with every section gathered under its heading
     */
    static List<Block> gathered(List<Block> blocks) {
        boolean parted = blocks.stream().anyMatch(block -> block instanceof Heading heading && heading.level() == 0);
        return grouped(parted ? blocks.stream().map(Sections::shifted).toList() : blocks);
    }

    private static Block shifted(Block block) {
        return block instanceof Heading heading ? heading.shifted() : block;
    }

    private static List<Block> grouped(List<Block> blocks) {
        List<Block> grouped = new ArrayList<>();
        int index = 0;
        while (index < blocks.size()) {
            int end = end(blocks, index);
            grouped.add(section(blocks, index, end));
            index = end;
        }
        return grouped;
    }

    private static int end(List<Block> blocks, int start) {
        return blocks.get(start) instanceof Heading heading ? end(blocks, start, heading.level()) : start + 1;
    }

    private static int end(List<Block> blocks, int start, int level) {
        return IntStream.range(start + 1, blocks.size())
            .filter(index -> blocks.get(index) instanceof Heading heading && heading.level() <= level)
            .findFirst().orElse(blocks.size());
    }

    private static Block section(List<Block> blocks, int start, int end) {
        Block block = blocks.get(start);
        return block instanceof Heading heading ? new Section(heading, grouped(blocks.subList(start + 1, end))) : block;
    }
}
