package eu.ciechanowiec.adocent.rule.markup.syntax;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

/**
 * The elements of one comma-separated field value, as RFC 9110 section 5.6.1 has a recipient read them.
 *
 * <p>The values of every field line carrying the field form one list, and empty elements are ignored.
 * A comma separates elements only outside a quoted string, where RFC 9110 section 5.6.4 lets a
 * backslash quote the character after it, so a parameter value may hold commas and semicolons without
 * changing which coding comes last. A value whose quoted string is never closed cannot be split with
 * certainty and is reported as ambiguous rather than read one way.
 *
 * @param values the field values, one for each field line carrying the field
 */
record HttpList(List<String> values) {

    private static final char COMMA = ',';

    private static final char QUOTE = '"';

    private static final char ESCAPE = '\\';

    private static final String PARAMETER = ";";

    /**
     * Copies the values so that the list stays the one that was read.
     */
    HttpList {
        values = List.copyOf(values);
    }

    /**
     * Gives the nonempty elements in order, each without surrounding whitespace.
     *
     * @return the elements
     */
    List<String> elements() {
        return this.values().stream().flatMap(value -> split(value).stream())
            .map(HttpText::trimmed).filter(element -> !element.isEmpty()).toList();
    }

    /**
     * Gives the lowercased names of the elements, each without its parameters.
     *
     * @return the element names
     */
    List<String> names() {
        return this.elements().stream()
            .map(element -> HttpText.trimmed(element.split(PARAMETER, -1)[0]).toLowerCase(Locale.ROOT)).toList();
    }

    /**
     * Tells whether any field line carries the field, even with an empty value.
     *
     * @return whether the field is present
     */
    boolean present() {
        return !this.values().isEmpty();
    }

    /**
     * Tells whether a value opens a quoted string that it never closes.
     *
     * @return whether any value leaves a quoted string open
     */
    boolean ambiguous() {
        return this.values().stream().anyMatch(value -> skipped(value) > value.length());
    }

    private static List<String> split(String value) {
        List<Integer> bounds = new ArrayList<>(List.of(-1));
        int index = 0;
        while (index < value.length()) {
            if (value.charAt(index) == COMMA) {
                bounds.add(index);
            }
            index = after(value, index);
        }
        bounds.add(value.length());
        return IntStream.range(1, bounds.size())
            .mapToObj(bound -> value.substring(bounds.get(bound - 1) + 1, bounds.get(bound))).toList();
    }

    private static int skipped(String value) {
        int index = 0;
        while (index < value.length()) {
            index = after(value, index);
        }
        return index;
    }

    private static int after(String value, int index) {
        return value.charAt(index) == QUOTE ? closed(value, index + 1) : index + 1;
    }

    private static int closed(String value, int index) {
        int next = index;
        while (next < value.length() && value.charAt(next) != QUOTE) {
            next += value.charAt(next) == ESCAPE ? 2 : 1;
        }
        return next + 1;
    }
}
