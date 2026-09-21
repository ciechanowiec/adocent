package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.SourceLine;
import java.util.List;
import java.util.Optional;

/**
 * Source-item occurrences inside the existing recognized outer bibliography section.
 *
 * <p>The candidate list is also read for masking and structural findings. A failed declaration
 * therefore cannot erase those duties by disappearing from the resolving entry projection.
 *
 * @param source the expanded document to read
 */
public record BibliographyItems(DocumentSource source) {

    private static final String MARKER = ".";

    /**
     * Gives recognized single-dot items, including malformed one-line declaration candidates.
     *
     * @return the items in expanded encounter order
     */
    public List<BibliographyItem> all() {
        return new SourcesSection(this.source()).followingPositions().stream()
            .flatMap(position -> this.at(position).stream()).toList();
    }

    /**
     * Gives only source items that declare genuine anchors.
     *
     * @return the occurrences projected into the public bibliography model
     */
    public List<BibliographyItem> declared() {
        return this.all().stream().filter(item -> item.declaration().declared()).toList();
    }

    private Optional<BibliographyItem> at(int position) {
        SourceLine line = this.source().at(position);
        if (!line.text().startsWith(MARKER)) {
            return Optional.empty();
        }
        return new AnchorDeclarations(line).all().stream()
            .filter(
                declaration -> MARKER.equals(line.text().substring(0, declaration.span().startColumn() - 1).strip())
            )
            .findFirst().map(declaration -> new BibliographyItem(this.source(), position, declaration));
    }
}
