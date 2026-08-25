package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.Anchor;
import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.MarkupIndex;
import java.util.List;
import java.util.stream.Collectors;

/**
 * The one pass over the retained sources that finds every piece of inline markup.
 *
 * <p>Anchors, cross references, footnotes and bibliography entries are swept together rather than
 * one kind at a time, because a reference is resolved against the very anchors this same pass found.
 * A second pass could resolve a reference against a different reading of the sources, and there is
 * only one reading of them.
 *
 * @param source the expanded sources to sweep
 */
record MarkupSweep(DocumentSource source) {

    /**
     * Sweeps the sources for every piece of inline markup the model holds.
     *
     * @return everything the sweep found
     */
    MarkupIndex index() {
        InlineMarkup markup = new InlineMarkup(
            new SourceScan(this.source(), new VerbatimRegions(this.source()).lines())
        );
        List<Anchor> declared = markup.anchors();
        return new MarkupIndex(
            declared,
            markup.references(declared.stream().map(Anchor::id).collect(Collectors.toUnmodifiableSet())),
            markup.footnotes(),
            new Bibliography(this.source(), declared).all()
        );
    }
}
