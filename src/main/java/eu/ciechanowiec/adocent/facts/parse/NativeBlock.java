package eu.ciechanowiec.adocent.facts.parse;

import eu.ciechanowiec.adocent.facts.Block;

/**
 * A verbatim block of the document paired with its native origin.
 *
 * @param block  the block of the public document body
 * @param origin the native occurrence, style and drawing facts of that block
 */
public record NativeBlock(Block block, BlockOrigin origin) {
}
