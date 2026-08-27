package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.SourceLine;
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
 * @param source the expanded sources the block is written in
 * @param start  the one-based number of the item line the block hangs under
 */
public record EntryBlock(DocumentSource source, int start) {

    private static final Pattern FIELD = Pattern.compile("^([^:]{1,64}?)::\\s*(.*)$");

    private static final Pattern ATTRIBUTE = Pattern.compile("^\\[.*]$");

    /**
     * Gives every field written under the item line, repetitions included.
     *
     * @return the fields, in the order they are written
     */
    public List<SourceField> fields() {
        return IntStream.rangeClosed(this.start() + 1, this.source().count())
            .boxed()
            .takeWhile(number -> continuing(this.source().at(number).text().strip()))
            .map(this.source()::at)
            .flatMap(line -> field(line).stream())
            .toList();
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
     * @param text the stripped text of the line
     * @return whether the line is blank, a block attribute or a field
     */
    public static boolean continuing(CharSequence text) {
        return text.isEmpty() || ATTRIBUTE.matcher(text).matches() || FIELD.matcher(text).matches();
    }
}
