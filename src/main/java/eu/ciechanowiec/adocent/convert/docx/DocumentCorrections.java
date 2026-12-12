package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.convert.docx.box.BoxBoundary;
import eu.ciechanowiec.adocent.convert.docx.code.CodeStyles;
import eu.ciechanowiec.adocent.convert.docx.numbering.ContinuationNumbers;
import eu.ciechanowiec.adocent.convert.docx.numbering.NumberingLevels;
import eu.ciechanowiec.adocent.convert.docx.table.TableCorrections;
import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import java.util.List;
import java.util.stream.Stream;

/**
 * Everything corrected in the body of a converted DOCX, in the order it is corrected.
 *
 * <p>The order carries meaning. The headings that say nothing go before the page is pinned, so that
 * no section is pinned twice over. The three corrections that need the numbering read back go last,
 * because each of them measures a paragraph against a numbering that everything before them has
 * finished changing.
 *
 * @param boxes  the private boundaries of the boxed blocks from this conversion
 * @param breaks the page breaks and thematic breaks marked in this conversion
 */
record DocumentCorrections(List<BoxBoundary> boxes, MarkedBreaks breaks) {

    DocumentCorrections {
        boxes = List.copyOf(boxes);
    }

    /**
     * Names everything corrected in the body, in order.
     *
     * @param levels        where every numbering of the document lays its items out
     * @param continuations the numberings that stand for a continuation rather than a list
     * @param anchors       the anchors something in the document points at
     * @param styles        the reference document's code fonts
     * @return the corrections to apply, first to last
     */
    List<PartTransform> all(
        NumberingLevels levels, ContinuationNumbers continuations, ReferencedAnchors anchors, CodeStyles styles
    ) {
        return Stream.of(
            this.body(), TableCorrections.all(), new MeasuredCorrections(this.boxes()).all(
                levels, continuations, anchors, styles
            )
        ).flatMap(List::stream)
            .toList();
    }

    /*
     * What is corrected before the page is pinned, which reads nothing back off the document. The
     * breaks are written first, so that every correction after them reads the breaks a word processor
     * draws rather than the paragraphs that marked them.
     */
    private List<PartTransform> body() {
        return Stream.of(
            List.<PartTransform>of(
                this.breaks(),
                new SeparatedAuthorEmail(),
                new StrippedEmptyHeadings(),
                new KeptParagraphHeaders(),
                new HighlightedPlaceholders()
            ),
            BlockCorrections.all(),
            List.<PartTransform>of(new A4Section())
        ).flatMap(List::stream)
            .toList();
    }
}
