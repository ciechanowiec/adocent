package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.api.BibliographyEntry;
import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.document.EntryBlock;
import eu.ciechanowiec.adocent.document.SourceField;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * One bibliography entry read as the form the guideline writes an entry in.
 *
 * <p>An entry is an anchor, a reference label repeated as the item's own italicized text, and a run
 * of fields opened by a horizontal attribute. Everything checked here is that form and nothing about
 * what the fields say, which the source rules read instead.
 *
 * @param source the expanded sources the entry is written in
 * @param entry  the entry to read
 */
record EntryForm(DocumentSource source, BibliographyEntry entry) {

    /**
     * The attribute the fields of an entry open with.
     */
    static final String STYLE = "[horizontal.source-fields]";

    private static final Pattern KEBAB = Pattern.compile("[a-z0-9]+(?:-[a-z0-9]+)*");

    private static final String TITLE = "Title";

    /**
     * Gives everything the entry departs from the written form of an entry in.
     *
     * @return the findings, in the order the parts they object to are written
     */
    List<Finding> findings() {
        return Stream.of(this.anchored(), this.labeled(), this.opened(), this.fielded())
            .flatMap(found -> found)
            .toList();
    }

    private Stream<Finding> anchored() {
        String declared = this.entry().anchor().id();
        return Stream.of(declared)
            .filter(identifier -> !KEBAB.matcher(identifier).matches())
            .map(
                identifier -> Finding.at(
                    this.entry(),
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
        String label = this.entry().label();
        return label.isBlank()
            ? Stream.of(Finding.at(this.entry(), "The bibliography entry declares no reference label"))
            : this.distinct(label);
    }

    /*
     * A label that repeats the anchor names nothing the anchor did not already name, so the entry
     * is asked for a name before it is asked to render that name in the item.
     */
    private Stream<Finding> distinct(String label) {
        return label.equals(this.entry().anchor().id())
            ? Stream.of(
                Finding.at(this.entry(), "The reference label repeats the anchor rather than naming the source")
            )
            : this.italicized(label);
    }

    private Stream<Finding> italicized(String label) {
        String written = this.item();
        return Stream.of("_%s_".formatted(label))
            .filter(expected -> !expected.equals(written))
            .map(
                expected -> Finding.at(
                    this.entry(),
                    "The entry item carries \"%s\" rather than the italicized reference label \"%s\""
                        .formatted(written, expected)
                )
            );
    }

    private Stream<Finding> opened() {
        return Stream.of(this.block().attribute())
            .filter(attribute -> attribute.filter(line -> STYLE.equals(line.text().strip())).isEmpty())
            .map(
                _ -> Finding.at(
                    this.entry(),
                    "The fields of the entry do not open with \"%s\" on the line under the item".formatted(STYLE)
                )
            );
    }

    private Stream<Finding> fielded() {
        Collection<String> seen = new HashSet<>();
        return this.block()
            .fields()
            .stream()
            .flatMap(field -> seen.add(field.key()) ? this.titled(field) : Stream.of(this.repeated(field)));
    }

    private Finding repeated(SourceField field) {
        return Finding.at(
            field.line(),
            "The field \"%s\" is written twice in one entry".formatted(field.key())
        );
    }

    private Stream<Finding> titled(SourceField field) {
        return Stream.of(field)
            .filter(written -> TITLE.equals(written.key()))
            .filter(written -> written.value().equals(this.entry().label()))
            .map(
                written -> Finding.at(
                    written.line(),
                    "The title repeats the reference label, which already gives it"
                )
            );
    }

    private EntryBlock block() {
        return new EntryBlock(this.source(), this.number());
    }

    /*
     * The entry's span names its original file and line. Field reading needs its position in the
     * expanded source instead, because an included file's first line need not be the document's first.
     */
    private int number() {
        List<SourceLine> lines = this.source().lines();
        return IntStream.range(0, lines.size())
            .filter(index -> lines.get(index).span().equals(this.entry().span()))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Bibliography entry has no matching source line")) + 1;
    }

    /*
     * What the item line writes after the anchor, which the guideline fixes as the reference label
     * in italics and nothing else.
     */
    private String item() {
        SourceLine line = this.source().at(this.number());
        String text = line.text().strip();
        int closed = text.indexOf("]]");
        return Optional.of(closed)
            .filter(index -> index >= 0)
            .map(index -> text.substring(index + 2).strip())
            .orElse(text);
    }
}
