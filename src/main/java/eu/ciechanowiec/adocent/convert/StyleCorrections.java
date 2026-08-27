package eu.ciechanowiec.adocent.convert;

import java.util.List;

/**
 * Everything corrected in the styles of a converted DOCX, in the order it is corrected.
 */
record StyleCorrections() {

    /**
     * Names everything corrected in the styles, in order.
     *
     * @return the corrections to apply, first to last
     */
    List<PartTransform> all() {
        return List.of(
            new LeftAlignedSourceCode(),
            new CompactFootnotes(),
            new SymmetricHeadingSpacing()
        );
    }
}
