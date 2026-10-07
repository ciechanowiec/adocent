package eu.ciechanowiec.adocent.convert;

import java.util.List;

/**
 * Everything corrected in the footnotes of a converted DOCX, in the order it is corrected.
 */
record FootnoteCorrections() {

    /**
     * Names everything corrected in the footnotes, in order.
     *
     * @return the corrections to apply, first to last
     */
    List<PartTransform> all() {
        return List.of(
            new SpacedFootnoteNumbers(),
            new AlignedFootnoteContinuations(),
            new HighlightedPlaceholders(),
            new EnclosedCodeSpans(true)
        );
    }
}
