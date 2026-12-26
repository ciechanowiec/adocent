package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.document.bibliography.BibliographyItem;
import eu.ciechanowiec.adocent.document.bibliography.BibliographyItems;
import eu.ciechanowiec.adocent.document.bibliography.EntryBlock;
import eu.ciechanowiec.adocent.document.bibliography.SourcesSection;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.CitationBibliographyMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.parse.SourceRecord;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Structural duties of explicit records that need no resolving declaration.
 *
 * @param parsed the document retaining native source-record facts
 */
record SourceRecordForm(ParsedDocument parsed) {

    /**
     * Reports missing entry headers and placement outside the existing canonical section.
     *
     * @return findings without inventing entry identities
     */
    List<Finding> findings() {
        Set<Integer> items = new BibliographyItems(this.parsed()).all().stream()
            .map(BibliographyItem::position).collect(Collectors.toUnmodifiableSet());
        return Stream.concat(
            this.parsed().facts().sourceRecords().stream()
                .filter(sourceRecord -> !items.contains(sourceRecord.position())).flatMap(this::orphan),
            new SourcesSection(this.parsed()).misplaced().stream().map(
                position -> Finding.at(
                    this.source().at(position),
                    WordingCatalog.carried().text(CitationBibliographyMessage.RECORD_OUTSIDE, this.language())
                )
            )
        ).toList();
    }

    private Stream<Finding> orphan(SourceRecord sourceRecord) {
        EntryBlock block = new EntryBlock(this.source(), sourceRecord.position(), Optional.of(sourceRecord));
        return Stream.concat(
            Stream.of(
                Finding.at(
                    this.source().at(sourceRecord.position()),
                    WordingCatalog.carried().text(CitationBibliographyMessage.RECORD_ITEM, this.language())
                )
            ),
            new SourceFieldForm(block, this.language()).findings().stream()
        );
    }

    private Language language() {
        return this.parsed().document().language();
    }

    private DocumentSource source() {
        return this.parsed().document().source();
    }
}
