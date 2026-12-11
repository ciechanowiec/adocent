package eu.ciechanowiec.adocent.document.bibliography;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.parse.SourceFieldValue;
import eu.ciechanowiec.adocent.facts.parse.SourceFields;
import eu.ciechanowiec.adocent.facts.parse.SourceRecord;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The block of lines a bibliography entry writes its fields in.
 *
 * <p>The fields of an entry follow its item line until a line appears that is neither blank, nor a
 * block attribute, nor a field of its own, which is what ends one entry and lets the next begin. The
 * block is read as the lines it is written on rather than as a map, so that a rule can place a
 * finding at the field it objects to and can see the same key written twice.
 *
 * <p>A preprocessor directive ends the block as well, although it is written with the two colons a
 * field is written with. The last entry of a bibliography is followed by the HTML footer the
 * document closes with, and reading the directive that opens that footer as a field would hang the
 * footer off the entry as a field the source-identity catalog has never heard of.
 *
 * @param source    the expanded sources the block is written in
 * @param start     the one-based number of the item line the block hangs under
 * @param ownership native ownership, absent for the legacy source-only reading
 */
public record EntryBlock(DocumentSource source, int start, Optional<SourceRecord> ownership) {

    /**
     * The explicit role that introduces a source record's fields.
     */
    public static final String STYLE = "[horizontal.source-fields]";

    private static final Pattern FIELD = Pattern.compile("^([^:]{1,64}?)::\\s*(.*)$");

    private static final Pattern ATTRIBUTE = Pattern.compile("^\\[.*]$");

    /**
     * Reads the retained source form without asserting native ownership.
     *
     * @param source the expanded sources
     * @param start  the item's expanded position
     */
    public EntryBlock(DocumentSource source, int start) {
        this(source, start, Optional.empty());
    }

    /**
     * Gives every field written under the item line, repetitions included.
     *
     * @return the fields, in the order they are written
     */
    public List<SourceField> fields() {
        if (this.ownership().isPresent()) {
            return this.parsed().stream().flatMap(fields -> fields.values().stream())
                .map(
                    field -> new SourceField(
                        field.key(), field.value(), this.source().at(
                            field.positions().stream().findFirst().orElse(this.start())
                        )
                    )
                ).toList();
        }
        return this.fieldLines().stream()
            .map(number -> field(this.source().at(number)).orElseThrow())
            .toList();
    }

    /**
     * Gives the field positions in the expanded source used to mask bibliography metadata.
     *
     * @return the one-based expanded positions, retaining repetitions across includes
     */
    public List<Integer> fieldLines() {
        if (this.ownership().isPresent()) {
            return this.parsed().stream().flatMap(fields -> fields.metadataLines().stream()).distinct().toList();
        }
        return IntStream.rangeClosed(this.start() + 1, this.source().count())
            .boxed()
            .takeWhile(number -> continuing(this.source().at(number)))
            .filter(number -> field(this.source().at(number)).isPresent())
            .toList();
    }

    /**
     * Gives the record selected by native parentage without a proximity fallback.
     *
     * @return the attached record, when ownership was established
     */
    public Optional<SourceFields> parsed() {
        return this.ownership().flatMap(SourceRecord::fields);
    }

    /**
     * Gives actual fields whose term and value do not occupy one physical source line.
     *
     * @return the offending term lines at their original locations
     */
    public List<SourceLine> divided() {
        return this.parsed().stream().flatMap(fields -> fields.values().stream())
            .filter(field -> field.singleLine().filter(valid -> !valid).isPresent()).map(SourceFieldValue::positions)
            .map(positions -> this.source().at(positions.stream().findFirst().orElse(this.start()))).toList();
    }

    /**
     * Gives the block attribute the fields open with, when one stands right under the item line.
     *
     * @return that line, or nothing when the line under the item line is not a block attribute
     */
    public Optional<SourceLine> attribute() {
        return Optional.of(this.start() + 1)
            .filter(number -> number <= this.source().count())
            .map(this.source()::at)
            .filter(line -> ATTRIBUTE.matcher(line.text().strip()).matches());
    }

    /**
     * Reads one line as a field of an entry.
     *
     * @param line the line to read
     * @return the field, or nothing when the line is not written as one
     */
    public static Optional<SourceField> field(SourceLine line) {
        Matcher written = FIELD.matcher(line.text().strip());
        return Stream.of(written)
            .filter(Matcher::matches)
            .map(match -> new SourceField(match.group(1).strip(), match.group(2).strip(), line))
            .findFirst();
    }

    /**
     * Says whether a line still belongs to the block rather than ending it.
     *
     * @param line the line to read
     * @return whether the document writes the line, and writes it blank, as a block attribute or as
     *         a field
     */
    public static boolean continuing(SourceLine line) {
        return new WrittenLine(line).written() && shaped(line.text().strip());
    }

    /**
     * Says whether text carries one of the shapes a line inside a block is written in.
     *
     * @param text the text of the line to read, stripped of the whitespace around it
     * @return whether the text is blank, a block attribute or a field
     */
    private static boolean shaped(String text) {
        return text.isEmpty() || ATTRIBUTE.matcher(text).matches() || FIELD.matcher(text).matches();
    }
}
