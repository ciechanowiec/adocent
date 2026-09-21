package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.DocumentSource;
import java.util.List;

/**
 * Source-item occurrences belonging to the recognized or recovered outer bibliography.
 *
 * <p>The candidate list is also read for masking and structural findings. A failed declaration
 * therefore cannot erase those duties by disappearing from the resolving entry projection.
 *
 * @param source the expanded document to read
 */
public record BibliographyItems(DocumentSource source) {

    /**
     * Gives recognized single-dot items, including malformed one-line declaration candidates.
     *
     * @return the items in expanded encounter order
     */
    public List<BibliographyItem> all() {
        return new SourcesSection(this.source()).itemPositions().stream()
            .flatMap(position -> BibliographyItem.at(this.source(), position).stream()).toList();
    }

    /**
     * Gives only source items that declare genuine anchors.
     *
     * @return the occurrences projected into the public bibliography model
     */
    public List<BibliographyItem> declared() {
        return this.all().stream().filter(item -> item.declaration().declared()).toList();
    }
}
