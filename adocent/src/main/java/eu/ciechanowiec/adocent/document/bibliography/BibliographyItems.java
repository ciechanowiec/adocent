package eu.ciechanowiec.adocent.document.bibliography;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.parse.SourceRecord;
import eu.ciechanowiec.adocent.memory.BoundedMemory;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Source-item occurrences belonging to the recognized or recovered outer bibliography.
 *
 * <p>The candidate list is also read for masking and structural findings. A failed declaration
 * therefore cannot erase those duties by disappearing from the resolving entry projection.
 *
 * @param source    the expanded document to read
 * @param ownership native source-record facts, absent for a source-only reading
 */
public record BibliographyItems(DocumentSource source, Optional<List<SourceRecord>> ownership) {

    /*
     * The items of a document, read once while the document is recent. Reading them costs a pass
     * over the whole sources section, while rules ask for them once per entry and field. The sources
     * and ownership facts are values, so a document read twice is remembered under the same key.
     */
    private static final BoundedMemory<BibliographyItems, List<BibliographyItem>> READ = BoundedMemory.ofDocuments();

    /**
     * Keeps supplied ownership facts immutable.
     */
    public BibliographyItems {
        ownership = ownership.map(List::copyOf);
    }

    /**
     * Reads candidates without claiming native ownership.
     *
     * @param source the expanded source lines
     */
    public BibliographyItems(DocumentSource source) {
        this(source, Optional.empty());
    }

    /**
     * Uses the ownership facts from the document's existing parse.
     *
     * @param parsed the assembled document and its native facts
     */
    public BibliographyItems(ParsedDocument parsed) {
        this(parsed.document().source(), Optional.of(parsed.facts().sourceRecords()));
    }

    /**
     * Gives recognized single-dot items, including malformed one-line declaration candidates.
     *
     * @return the items in expanded encounter order
     */
    public List<BibliographyItem> all() {
        return READ.recalled(this, BibliographyItems::read);
    }

    private List<BibliographyItem> read() {
        return Stream.concat(
            new SourcesSection(this.source(), this.ownership()).itemPositions().stream(),
            this.ownership().stream().flatMap(List::stream).map(SourceRecord::position)
        ).distinct().sorted().flatMap(position -> BibliographyItem.at(this.source(), position).stream())
            .map(this::owned).toList();
    }

    /**
     * Gives only source items that declare genuine anchors.
     *
     * @return the occurrences projected into the public bibliography model
     */
    public List<BibliographyItem> declared() {
        return this.all().stream().filter(item -> item.declaration().declared()).toList();
    }

    private BibliographyItem owned(BibliographyItem item) {
        Optional<SourceRecord> sourceRecord = this.ownership().map(
            records -> records.stream()
                .filter(found -> found.position() == item.position()).findFirst().orElseThrow()
        );
        return new BibliographyItem(item.source(), item.position(), item.declaration(), sourceRecord);
    }
}
