package eu.ciechanowiec.adocent.rule.structure;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The list marker one line opens a list item with, if it opens one at all.
 *
 * <p>A marker is always followed by whitespace and then by something, which is what separates a
 * marker from the two constructs that read like one: a block title, written {@code .Title} with no
 * space, and a bold span, written {@code *word*} with no space either. The rank a marker carries is
 * the position of the marker on the six-level ladder of the writing guideline, four dot levels
 * followed by two asterisk levels, so a deeper marker always carries a higher rank than a shallower
 * one whichever of the two ladders each of them is written on.
 *
 * @param line the line to read the marker of
 */
record ListMarker(StructureLine line) {

    private static final Pattern ORDERED = Pattern.compile("^(\\.+)\\s+\\S");

    private static final Pattern UNORDERED = Pattern.compile("^(\\*+)\\s+\\S");

    /*
     * A labeled list item is written as a term followed by two colons. The term is reluctant so that
     * the first pair of colons on the line ends it rather than the last.
     */
    private static final Pattern LABELED = Pattern.compile("^\\s*\\S.*?::(\\s|$)");

    private static final int DOTS = 4;

    /**
     * Gives the dots of an ordered marker.
     *
     * @return the dots the line opens an ordered item with, or an empty result when it opens none
     */
    Optional<String> ordered() {
        return marker(ORDERED, this.line());
    }

    /**
     * Gives the asterisks of an unordered marker.
     *
     * @return the asterisks the line opens an unordered item with, or an empty result when it opens
     *         none
     */
    Optional<String> unordered() {
        return marker(UNORDERED, this.line());
    }

    /**
     * Gives the marker of the line, whichever ladder it is written on.
     *
     * @return the marker the line opens an item with, or an empty result when it opens none
     */
    Optional<String> written() {
        return this.ordered().or(this::unordered);
    }

    /**
     * Gives the position of the marker on the six-level ladder of the writing guideline.
     *
     * @return the rank of the marker, or an empty result when the line opens no item
     */
    Optional<Integer> rank() {
        return this.ordered()
            .map(String::length)
            .or(() -> this.unordered().map(marker -> DOTS + marker.length()));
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
