package eu.ciechanowiec.adocent.facts;

import java.util.List;

/**
 * The inline source markup of a document, swept out of the retained sources.
 *
 * <p>Anchors, cross references and bibliography entries are all inline markup, which the parser
 * either files away without a place or resolves away entirely. All three are therefore swept
 * out of the retained sources, and they are swept once so that a reference is resolved against the
 * very anchors this same sweep found.
 *
 * @param anchors      the anchors declared anywhere in the document
 * @param references   the cross references the document makes, each resolved against those anchors
 * @param bibliography the bibliography entries the document writes
 */
public record MarkupIndex(
    List<Anchor> anchors,
    List<Reference> references,
    List<BibliographyEntry> bibliography
) {

    /**
     * Copies every collection so that the index stays the sweep that produced it.
     */
    public MarkupIndex {
        anchors = List.copyOf(anchors);
        references = List.copyOf(references);
        bibliography = List.copyOf(bibliography);
    }
}
