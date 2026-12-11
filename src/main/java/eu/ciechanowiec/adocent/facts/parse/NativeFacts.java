package eu.ciechanowiec.adocent.facts.parse;

import eu.ciechanowiec.adocent.facts.Block;
import java.util.List;
import java.util.Optional;

/**
 * What the native tree of one parse established about the document besides its public model.
 *
 * @param sourceRecords the native bibliography ownership, one record for each candidate entry
 * @param headings      the native headings, in the order the document writes them
 * @param blocks        every verbatim block whose native occurrence was established, in written order
 * @param structure     the native structural ownership of prose, lists, tables and references
 */
public record NativeFacts(
    List<SourceRecord> sourceRecords, List<ParsedHeading> headings, List<NativeBlock> blocks,
    DocumentStructure structure
) {

    /**
     * Copies every collection so that the facts stay the facts the parse produced.
     */
    public NativeFacts {
        sourceRecords = List.copyOf(sourceRecords);
        headings = List.copyOf(headings);
        blocks = List.copyOf(blocks);
    }

    /**
     * Gives the native origin of one block of the document body.
     *
     * @param block a block of the public document body
     * @return the origin of that block, or nothing when its native occurrence was not established
     */
    public Optional<BlockOrigin> origin(Block block) {
        return this.blocks().stream()
            .filter(read -> read.block().span().equals(block.span()) && read.block().equals(block))
            .map(NativeBlock::origin)
            .findFirst();
    }

    /**
     * Gives the blocks whose native content establishes a supported drawing.
     *
     * <p>Literal or listing syntax alone supplies no diagram identity, so only a block whose native
     * content was assessed as a drawing is one of these.
     *
     * @return the recognised drawings, in the order they are written
     */
    public List<Block> diagrams() {
        return this.blocks().stream().filter(read -> read.origin().diagram()).map(NativeBlock::block).toList();
    }
}
