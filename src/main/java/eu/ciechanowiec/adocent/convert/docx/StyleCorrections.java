package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.convert.docx.note.CompactFootnotes;
import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * Everything corrected in the styles of a converted DOCX, in the order it is corrected.
 */
@UtilityClass
final class StyleCorrections {

    /**
     * Names everything corrected in the styles, in order.
     *
     * @return the corrections to apply, first to last
     */
    static List<PartTransform> all() {
        return List.of(
            new LeftAlignedSourceCode(),
            new CompactFootnotes(),
            new SymmetricHeadingSpacing()
        );
    }
}
