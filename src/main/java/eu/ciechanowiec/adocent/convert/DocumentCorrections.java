package eu.ciechanowiec.adocent.convert;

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
 * @param examples the private example boundaries from this conversion
 */
record DocumentCorrections(List<ExampleBoundary> examples) {

    DocumentCorrections {
        examples = List.copyOf(examples);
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
        return Stream.of(body(), new TableCorrections().all(), this.measured(levels, continuations, anchors, styles))
            .flatMap(List::stream)
            .toList();
    }

    /*
     * What is corrected before the page is pinned, which reads nothing back off the document.
     */
    private static List<PartTransform> body() {
        return List.of(
            new SeparatedAuthorEmail(),
            new StrippedEmptyHeadings(),
            new KeptParagraphHeaders(),
            new HighlightedPlaceholders(),
            new A4Section()
        );
    }

    /*
     * What is corrected last, each of it measuring a paragraph against what everything before it has
     * finished changing.
     */
    private List<PartTransform> measured(
        NumberingLevels levels, ContinuationNumbers continuations, ReferencedAnchors anchors, CodeStyles styles
    ) {
        return List.of(
            new AlignedListContinuations(levels, continuations),
            new ExampleBoxes(this.examples(), levels),
            new ResizedImages(levels),
            new FittedCodeBlocks(levels, styles),
            new StrippedBookmarks(anchors)
        );
    }
}
