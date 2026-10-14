package eu.ciechanowiec.adocent.convert;

import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * Everything corrected in the footnotes of a converted DOCX, in the order it is corrected.
 */
@UtilityClass
final class FootnoteCorrections {

    /**
     * Names everything corrected in the footnotes, in order.
     *
     * @return the corrections to apply, first to last
     */
    static List<PartTransform> all() {
        return List.of(
            new SpacedFootnoteNumbers(),
            new AlignedFootnoteContinuations(),
            new HighlightedPlaceholders(),
            new EnclosedCodeSpans(true)
        );
    }
}
