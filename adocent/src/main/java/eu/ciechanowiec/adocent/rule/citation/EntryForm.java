package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.document.bibliography.BibliographyItem;
import eu.ciechanowiec.adocent.document.bibliography.EntryBlock;
import eu.ciechanowiec.adocent.document.inline.AnchorDeclaration;
import eu.ciechanowiec.adocent.document.inline.AnchorIdentifier;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.CitationEntryMessage;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.stream.Stream;

/**
 * One bibliography entry read as the form the guideline writes an entry in.
 *
 * <p>An entry is an anchor, a reference label repeated as the item's own italicized text, and a run
 * of fields opened by a horizontal attribute. Everything checked here is that form and nothing about
 * what the fields say, which the source rules read instead.
 *
 * @param entry the specific expanded source-item occurrence to read
 */
record EntryForm(BibliographyItem entry, Language language) {

    private static final WordingCatalog WORDING = WordingCatalog.carried();

    /**
     * Gives everything the entry departs from the written form of an entry in.
     *
     * @return the findings, in the order the parts they object to are written
     */
    List<Finding> findings() {
        return Stream.of(
            this.anchored(), this.labeled(), this.opened(), this.owned(), new SourceFieldForm(
                this.block(), this.language()
            ).findings()
                .stream()
        ).flatMap(found -> found)
            .toList();
    }

    private Stream<Finding> anchored() {
        AnchorDeclaration declaration = this.entry().declaration();
        if (!declaration.complete() || !new AnchorIdentifier(declaration.identifier()).declared()) {
            return Stream.of(
                Finding.at(this.entry().line(), WORDING.text(CitationEntryMessage.ENTRY_ANCHOR, this.language()))
            );
        }
        return Stream.of(declaration.identifier())
            .filter(identifier -> !new AnchorIdentifier(identifier).kebab())
            .map(
                identifier -> Finding.at(
                    this.entry().line(),
                    WORDING.formatted(CitationEntryMessage.ANCHOR_CASE, this.language(), identifier)
                )
            );
    }

    /*
     * The label is what every reference to the entry renders as, so an entry without one renders as
     * its own identifier, and two entries sharing one label render as one source under two numbers.
     */
    private Stream<Finding> labeled() {
        if (!this.entry().declaration().complete()) {
            return Stream.empty();
        }
        String label = this.entry().label();
        return label.isBlank()
            ? Stream.of(Finding.at(this.entry().line(), WORDING.text(CitationEntryMessage.NO_LABEL, this.language())))
            : this.distinct(label);
    }

    /*
     * A label that repeats the anchor names nothing the anchor did not already name, so the entry
     * is asked for a name before it is asked to render that name in the item.
     */
    private Stream<Finding> distinct(String label) {
        return label.equals(this.entry().declaration().identifier())
            ? Stream.of(
                Finding.at(
                    this.entry().line(), WORDING.text(CitationEntryMessage.LABEL_REPEATS_ANCHOR, this.language())
                )
            )
            : this.italicized(label);
    }

    private Stream<Finding> italicized(String label) {
        String written = this.entry().text();
        return Stream.of("_%s_".formatted(label))
            .filter(expected -> !expected.equals(written))
            .map(
                expected -> Finding.at(
                    this.entry().line(),
                    WORDING.formatted(CitationEntryMessage.ITEM_LABEL, this.language(), written, expected)
                )
            );
    }

    private Stream<Finding> opened() {
        boolean declared = this.block().attribute().filter(line -> EntryBlock.STYLE.equals(line.text().strip()))
            .isPresent();
        if (!declared) {
            return Stream.of(
                Finding.at(
                    this.entry().line(),
                    WORDING.formatted(CitationEntryMessage.FIELDS_OPENING, this.language(), EntryBlock.STYLE)
                )
            );
        }
        return this.block().parsed().filter(fields -> !fields.styled()).stream()
            .map(
                fields -> Finding.at(
                    fields.position().map(this.entry().source()::at).orElse(this.entry().line()),
                    WORDING.text(CitationEntryMessage.FIELDS_ROLE, this.language())
                )
            );
    }

    private Stream<Finding> owned() {
        return this.entry().ownership().filter(sourceRecord -> sourceRecord.fields().isEmpty()).stream()
            .map(
                _ -> Finding.at(
                    this.entry().line(),
                    WORDING.text(CitationEntryMessage.FIELDS_LIST, this.language())
                )
            );
    }

    private EntryBlock block() {
        return this.entry().block();
    }
}
