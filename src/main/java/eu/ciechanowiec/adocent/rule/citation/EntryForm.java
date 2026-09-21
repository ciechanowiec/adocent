package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.document.AnchorDeclaration;
import eu.ciechanowiec.adocent.document.AnchorIdentifier;
import eu.ciechanowiec.adocent.document.BibliographyItem;
import eu.ciechanowiec.adocent.document.EntryBlock;
import eu.ciechanowiec.adocent.document.SourceField;
import java.util.Collection;
import java.util.HashSet;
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
record EntryForm(BibliographyItem entry) {

    /**
     * Gives everything the entry departs from the written form of an entry in.
     *
     * @return the findings, in the order the parts they object to are written
     */
    List<Finding> findings() {
        return Stream.of(this.anchored(), this.labeled(), this.opened(), this.owned(), this.fielded(), this.divided())
            .flatMap(found -> found)
            .toList();
    }

    private Stream<Finding> anchored() {
        AnchorDeclaration declaration = this.entry().declaration();
        if (!declaration.complete() || !new AnchorIdentifier(declaration.identifier()).declared()) {
            return Stream.of(
                Finding.at(this.entry().line(), "The bibliography entry does not declare a valid one-line anchor")
            );
        }
        return Stream.of(declaration.identifier())
            .filter(identifier -> !new AnchorIdentifier(identifier).kebab())
            .map(
                identifier -> Finding.at(
                    this.entry().line(),
                    "The bibliography anchor \"%s\" is not written in lowercase kebab case"
                        .formatted(identifier)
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
            ? Stream.of(Finding.at(this.entry().line(), "The bibliography entry declares no reference label"))
            : this.distinct(label);
    }

    /*
     * A label that repeats the anchor names nothing the anchor did not already name, so the entry
     * is asked for a name before it is asked to render that name in the item.
     */
    private Stream<Finding> distinct(String label) {
        return label.equals(this.entry().declaration().identifier())
            ? Stream.of(
                Finding.at(this.entry().line(), "The reference label repeats the anchor rather than naming the source")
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
                    "The entry item carries \"%s\" rather than the italicized reference label \"%s\""
                        .formatted(written, expected)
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
                    "The fields of the entry do not open with \"%s\" on the line under the item".formatted(
                        EntryBlock.STYLE
                    )
                )
            );
        }
        return this.block().parsed().filter(fields -> !fields.styled()).stream()
            .map(
                fields -> Finding.at(
                    fields.position().map(this.entry().source()::at).orElse(this.entry().line()),
                    "The source-fields role does not belong to the entry's parsed description list"
                )
            );
    }

    private Stream<Finding> owned() {
        return this.entry().ownership().filter(sourceRecord -> sourceRecord.fields().isEmpty()).stream()
            .map(
                _ -> Finding.at(
                    this.entry().line(),
                    "The source fields are not one description list attached directly to this outer ordered item"
                )
            );
    }

    private Stream<Finding> divided() {
        return this.block().divided().stream().map(
            line -> Finding.at(
                line,
                "Each source field and its value must occupy one physical source line "
                    + "without shared or attached content"
            )
        );
    }

    private Stream<Finding> fielded() {
        Collection<String> seen = new HashSet<>();
        return this.block()
            .fields()
            .stream()
            .filter(field -> !seen.add(field.key()))
            .map(this::repeated);
    }

    private Finding repeated(SourceField field) {
        return Finding.at(
            field.line(),
            "The field \"%s\" is written twice in one entry".formatted(field.key())
        );
    }

    private EntryBlock block() {
        return this.entry().block();
    }
}
