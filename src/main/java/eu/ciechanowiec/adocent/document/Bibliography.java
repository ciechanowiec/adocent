package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceClass;
import eu.ciechanowiec.adocent.facts.SourceRecord;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The bibliography entries a document writes.
 *
 * <p>An entry is a numbered list item that declares an anchor and repeats its own reference label,
 * and it is written in the bibliography section rather than anywhere the document pleases. Body
 * prose writes that same shape whenever it opens a numbered definition with an anchor, so the
 * section is found first, with an explicit source-fields record corroborating a missing section.
 * The fields written under an entry
 * follow it until a line appears that is neither blank, nor a block attribute, nor a field of its
 * own.
 *
 * @param source    the expanded sources the entries are read from
 * @param ownership native source-record facts, absent for a source-only reading
 */
record Bibliography(DocumentSource source, Optional<List<SourceRecord>> ownership) {

    private static final List<Map.Entry<SourceClass, List<String>>> CLASSES = List.of(
        Map.entry(SourceClass.ARCHIVED_FILE, List.of("Archived as", "SHA-256")),
        Map.entry(SourceClass.REQUEST, List.of("Request of", "By")),
        Map.entry(SourceClass.NOT_ARCHIVABLE, List.of("Not archived")),
        Map.entry(SourceClass.WEB_SOURCE, List.of("URL", "Accessed"))
    );

    Bibliography(DocumentSource source) {
        this(source, Optional.empty());
    }

    /**
     * Gives every bibliography entry the document writes.
     *
     * @return the entries, in the order they are written
     */
    List<BibliographyEntry> all() {
        return new BibliographyItems(this.source(), this.ownership()).declared().stream().map(Bibliography::entry)
            .toList();
    }

    /**
     * Gives the expanded positions of recognized item and field lines, including malformed candidates.
     *
     * @return the one-based positions to mask as source metadata
     */
    Set<Integer> lines() {
        return new BibliographyItems(this.source(), this.ownership()).all().stream()
            .flatMap(item -> Stream.concat(Stream.of(item.position()), item.block().fieldLines().stream()))
            .collect(Collectors.toUnmodifiableSet());
    }

    private static BibliographyEntry entry(BibliographyItem item) {
        Map<String, String> fields = fields(item);
        return new BibliographyEntry(
            item.declaration().anchor().orElseThrow(), item.label(), fields, classOf(fields.keySet()),
            Optional.ofNullable(fields.get("Type")), Optional.ofNullable(fields.get("Status")), item.span()
        );
    }

    private static Map<String, String> fields(BibliographyItem item) {
        return item.block().fields().stream().collect(
            Collectors.collectingAndThen(
                Collectors.toMap(SourceField::key, SourceField::value, (_, repeated) -> repeated, LinkedHashMap::new),
                Collections::unmodifiableMap
            )
        );
    }

    private static SourceClass classOf(Collection<String> labels) {
        return CLASSES.stream()
            .filter(declared -> labels.containsAll(declared.getValue()))
            .map(Map.Entry::getKey)
            .findFirst()
            .orElse(SourceClass.UNCLASSIFIED);
    }
}
