package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.convert.docx.code.EnclosedCodeSpans;
import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * Everything corrected about the blocks of a converted DOCX, in the order it is corrected.
 *
 * <p>The order carries meaning. A label is named before the spans of code are marked, because naming
 * it reads the paragraph the intermediate anchored and marking a span rewrites the runs inside one.
 */
@UtilityClass
final class BlockCorrections {

    /**
     * Names everything corrected about the blocks, in order.
     *
     * @return the corrections to apply, first to last
     */
    static List<PartTransform> all() {
        return List.of(
            new CaptionedBlockLabels(),
            new EnclosedCodeSpans()
        );
    }
}
