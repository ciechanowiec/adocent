package eu.ciechanowiec.adocent.document;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Everything of a document that is read from the sources rather than from the parsed tree.
 *
 * <p>Anchors, cross references, footnotes and bibliography entries are all inline markup, which the
 * parser either files away without a place or resolves away entirely. All four are therefore swept
 * out of the retained sources, and they are swept once so that a reference is resolved against the
 * very anchors this same sweep found.
 *
 * @param anchors      the anchors declared anywhere in the document
 * @param references   the cross references the document makes, each resolved against those anchors
 * @param footnotes    the footnotes the document writes
 * @param bibliography the bibliography entries the document writes
 */
public record MarkupIndex(
    List<Anchor> anchors,
    List<Reference> references,
    List<Footnote> footnotes,
    List<BibliographyEntry> bibliography
) {

    /**
     * Copies every collection so that the index stays the sweep that produced it.
     */
    public MarkupIndex {
        anchors = List.copyOf(anchors);
        references = List.copyOf(references);
        footnotes = List.copyOf(footnotes);
        bibliography = List.copyOf(bibliography);
    }

    /**
     * Sweeps the sources for every piece of inline markup the model holds.
     *
     * @param source the expanded sources to sweep
     * @return everything the sweep found
     */
    static MarkupIndex sweptFrom(DocumentSource source) {
        InlineMarkup markup = new InlineMarkup(
            new SourceScan(source, new VerbatimRegions(source).lines())
        );
        List<Anchor> declared = markup.anchors();
        return new MarkupIndex(
            declared,
            markup.references(declared.stream().map(Anchor::id).collect(Collectors.toUnmodifiableSet())),
            markup.footnotes(),
            new Bibliography(source, declared).all()
        );
    }
}
