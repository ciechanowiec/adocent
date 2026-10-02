package eu.ciechanowiec.adocent.convert;

import java.util.List;

/**
 * Everything corrected about the blocks of a converted DOCX, in the order it is corrected.
 *
 * <p>The order carries meaning. A label is named before the spans of code are marked, because naming
 * it reads the paragraph the intermediate anchored and marking a span rewrites the runs inside one.
 */
record BlockCorrections() {

    /**
     * Names everything corrected about the blocks, in order.
     *
     * @return the corrections to apply, first to last
     */
    List<PartTransform> all() {
        return List.of(
            new CaptionedBlockLabels(),
            new EnclosedCodeSpans()
        );
    }
}
