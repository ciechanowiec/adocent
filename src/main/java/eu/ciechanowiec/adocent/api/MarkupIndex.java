package eu.ciechanowiec.adocent.api;

import java.util.List;
import java.util.Optional;

/**
 * Inline source markup and optional native structural ownership of the same document.
 *
 * <p>Anchors, cross references, footnotes and bibliography entries are all inline markup, which the
 * parser either files away without a place or resolves away entirely. All four are therefore swept
 * out of the retained sources, and they are swept once so that a reference is resolved against the
 * very anchors this same sweep found. Native structure is retained from the existing parse.
 *
 * @param anchors      the anchors declared anywhere in the document
 * @param references   the cross references the document makes, each resolved against those anchors
 * @param footnotes    the footnotes the document writes
 * @param bibliography the bibliography entries the document writes
 * @param structure    the assessed native structural ownership, absent for a legacy source-only index
 */
public record MarkupIndex(
    List<Anchor> anchors,
    List<Reference> references,
    List<Footnote> footnotes,
    List<BibliographyEntry> bibliography,
    Optional<DocumentStructure> structure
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
     * Preserves construction of an index without native structural assessment.
     *
     * @param anchors      declared anchors
     * @param references   resolved cross references
     * @param footnotes    declared footnotes
     * @param bibliography declared source entries
     */
    public MarkupIndex(
        List<Anchor> anchors, List<Reference> references, List<Footnote> footnotes,
        List<BibliographyEntry> bibliography
    ) {
        this(anchors, references, footnotes, bibliography, Optional.empty());
    }
}
