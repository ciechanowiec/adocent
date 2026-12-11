package eu.ciechanowiec.adocent.rule.structure.list;

import eu.ciechanowiec.adocent.rule.structure.reading.StructureLine;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The list marker one line opens a list item with, if it opens one at all.
 *
 * <p>A marker is always followed by whitespace and then by something, which is what separates a
 * marker from the two constructs that read like one: a block title, written {@code .Title} with no
 * space, and a bold span, written {@code *word*} with no space either. The rank a marker carries is
 * the number of dots in an ordered marker. Other forms are recognized so that invalid list syntax
 * still opens a boundary, but they have no rank in the ordered hierarchy.
 *
 * @param line the line to read the marker of
 */
record ListMarker(StructureLine line) {

    private static final Pattern ORDERED = Pattern.compile("^[ \\t]*(\\.+)\\s+\\S");

    private static final Pattern UNORDERED = Pattern.compile("^[ \\t]*(\\*+|-)\\s+\\S");

    private static final Pattern EXPLICIT = Pattern.compile("^[ \\t]*(\\d+\\.|[a-zA-Z]\\.|[IVXivx]+\\))\\s+\\S");

    /*
     * A labeled list item is written as a term followed by two colons. The term is reluctant so that
     * the first pair of colons on the line ends it rather than the last.
     */
    private static final Pattern LABELED = Pattern.compile("^\\s*\\S.*?::(\\s|$)");

    /**
     * Gives the dots of an ordered marker.
     *
     * @return the dots the line opens an ordered item with, or an empty result when it opens none
     */
    Optional<String> ordered() {
        return marker(ORDERED, this.line());
    }

    /**
     * Gives the asterisks or hyphen of an unordered marker.
     *
     * @return the marker the line opens an unordered item with, or an empty result when it opens
     *         none
     */
    Optional<String> unordered() {
        return marker(UNORDERED, this.line());
    }

    /**
     * Gives an explicit numeral or letter used instead of dots.
     *
     * @return the explicit marker, or an empty result when the line opens none
     */
    Optional<String> explicit() {
        return marker(EXPLICIT, this.line());
    }

    /**
     * Gives the marker of the line, including forms the guideline prohibits.
     *
     * @return the marker the line opens an item with, or an empty result when it opens none
     */
    Optional<String> written() {
        return this.ordered().or(this::unordered).or(this::explicit);
    }

    /**
     * Gives the position of a dot marker in the ordered hierarchy.
     *
     * @return the rank of the marker, or an empty result when the line opens no item
     */
    Optional<Integer> rank() {
        return this.ordered().map(String::length);
    }

    /**
     * Says whether the line opens a list item of any of the three kinds.
     *
     * @return whether the line opens an ordered, an unordered or a labeled item
     */
    boolean opensList() {
        return this.written().isPresent()
            || LABELED.matcher(this.line().written().text()).find();
    }

    private static Optional<String> marker(Pattern shape, StructureLine line) {
        Matcher found = shape.matcher(line.written().text());
        return found.find() ? Optional.of(found.group(1)) : Optional.empty();
    }
}
