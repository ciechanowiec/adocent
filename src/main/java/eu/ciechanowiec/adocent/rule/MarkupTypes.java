package eu.ciechanowiec.adocent.rule;

import eu.ciechanowiec.adocent.api.Anchor;
import eu.ciechanowiec.adocent.api.BibliographyEntry;
import eu.ciechanowiec.adocent.api.Footnote;
import eu.ciechanowiec.adocent.api.MarkupIndex;
import eu.ciechanowiec.adocent.api.Reference;
import java.util.List;

/**
 * What a sweep of the sources found: every anchor, cross reference, footnote and bibliography entry.
 */
record MarkupTypes() {

    List<Class<?>> types() {
        return List.of(
            MarkupIndex.class,
            Anchor.class,
            Reference.class,
            Footnote.class,
            BibliographyEntry.class
        );
    }
}
