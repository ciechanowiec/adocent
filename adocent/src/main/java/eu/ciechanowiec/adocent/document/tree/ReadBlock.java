package eu.ciechanowiec.adocent.document.tree;

import eu.ciechanowiec.adocent.facts.Block;
import eu.ciechanowiec.adocent.facts.parse.BlockOrigin;
import eu.ciechanowiec.adocent.facts.parse.NativeBlock;
import java.util.Optional;

/**
 * One verbatim block as the parse read it, with its native origin when the parse established one.
 *
 * @param block  the block of the public document body
 * @param origin the native occurrence of the block, absent when the parse gave no source cursor for it
 */
public record ReadBlock(Block block, Optional<BlockOrigin> origin) {

    /**
     * Gives the block together with its origin, when the origin was established.
     *
     * @return the block and its origin, or nothing when the parse established no origin
     */
    public Optional<NativeBlock> assessed() {
        return this.origin().map(read -> new NativeBlock(this.block(), read));
    }
}
