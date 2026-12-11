package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.document.inline.InlineMarkup;
import eu.ciechanowiec.adocent.document.inline.ReferenceBoundaries;
import eu.ciechanowiec.adocent.document.inline.SourceScan;
import eu.ciechanowiec.adocent.document.line.VerbatimRegions;
import eu.ciechanowiec.adocent.document.prose.ProseContext;
import eu.ciechanowiec.adocent.facts.Anchor;
import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.MarkupIndex;
import eu.ciechanowiec.adocent.facts.parse.DocumentStructure;
import java.util.List;
import java.util.stream.Collectors;

/**
 * The one pass over the retained sources that finds every piece of inline markup.
 *
 * <p>Anchors, cross references and footnotes are swept together rather than one kind at a time,
 * because a reference is resolved against the very anchors this same pass found. A second pass could
 * resolve a reference against a different reading of the sources, and there is only one reading of
 * them.
 *
 * <p>The bibliography is read before the sweep, because the author wording every footnote body is
 * read through masks the bibliography, and the sweep is handed the entries that reading found.
 *
 * @param structure    native ownership from the existing parse
 * @param bibliography the bibliography entries the sources declare
 * @param context      what every piece of prose is built with, the expanded sources among it
 */
record MarkupSweep(DocumentStructure structure, List<BibliographyEntry> bibliography, ProseContext context) {

    MarkupSweep {
        bibliography = List.copyOf(bibliography);
    }

    /**
     * Sweeps the sources for every piece of inline markup the model holds.
     *
     * @return everything the sweep found
     */
    MarkupIndex index() {
        DocumentSource source = this.context().spans().source();
        InlineMarkup markup = new InlineMarkup(
            new SourceScan(source, new VerbatimRegions(source).lines()),
            new ReferenceBoundaries(source, this.structure().references().paragraphs())
        );
        List<Anchor> declared = markup.anchors();
        return new MarkupIndex(
            declared,
            markup.references(declared.stream().map(Anchor::id).collect(Collectors.toUnmodifiableSet())),
            this.bibliography()
        );
    }
}
