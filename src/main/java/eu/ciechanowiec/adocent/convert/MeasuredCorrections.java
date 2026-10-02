package eu.ciechanowiec.adocent.convert;

import java.util.List;

/**
 * Everything corrected last in the body of a converted DOCX, in the order it is corrected.
 *
 * <p>Each of these measures a paragraph against a document that everything before them has finished
 * changing: where a numbering lays its items out, how wide a block of code may be drawn, how much of
 * the page an image may take. A block of code is boxed before it is fitted, so that fitting measures
 * the cell the box gives it rather than the column it stood in. They are therefore named apart from the corrections
 * that merely rewrite
 * what they are given, and are applied after all of those.
 *
 * @param examples the private example boundaries from this conversion
 */
record MeasuredCorrections(List<ExampleBoundary> examples) {

    MeasuredCorrections {
        examples = List.copyOf(examples);
    }

    /**
     * Names everything corrected last, in order.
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
        return List.of(
            new AlignedListContinuations(levels, continuations),
            new ExampleBoxes(this.examples(), levels),
            new BoxedSourceCode(levels),
            new ResizedImages(levels),
            new FittedCodeBlocks(levels, styles),
            new StrippedBookmarks(anchors)
        );
    }
}
