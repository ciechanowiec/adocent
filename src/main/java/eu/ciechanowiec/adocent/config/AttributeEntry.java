package eu.ciechanowiec.adocent.config;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One AsciiDoc attribute entry written on a line of its own, such as {@code :toc: left}.
 *
 * <p>An entry sets its attribute, or unsets it when an exclamation mark stands before or after the
 * name, as in {@code :!example-caption:} and {@code :example-caption!:}. Asciidoctor reads attribute
 * names without regard to case, so the name is held in lower case. The value is what follows the
 * name after the separating whitespace, without trailing whitespace, and is empty for an entry that
 * writes none.
 *
 * @param name  the attribute name in lower case, without an exclamation mark
 * @param value the written value, empty when the entry writes none or unsets the attribute
 * @param unset whether the entry unsets the attribute
 */
public record AttributeEntry(String name, String value, boolean unset) {

    private static final Pattern ENTRY = Pattern.compile("^:(!?)([\\p{Alnum}_][\\p{Alnum}_-]*)(!?):(?:[ \\t]+(.*))?$");

    private static final String UNSET_MARK = "!";

    /**
     * Reads a source line as an attribute entry.
     *
     * @param line the source line as written
     * @return the entry, or nothing when the line is no attribute entry
     */
    public static Optional<AttributeEntry> read(String line) {
        Matcher matcher = ENTRY.matcher(line.stripTrailing());
        if (!matcher.matches()) {
            return Optional.empty();
        }
        boolean unset = UNSET_MARK.equals(matcher.group(1)) || UNSET_MARK.equals(matcher.group(3));
        String value = Optional.ofNullable(matcher.group(4)).map(String::strip).orElse("");
        return Optional.of(
            new AttributeEntry(matcher.group(2).toLowerCase(Locale.ROOT), unset ? "" : value, unset)
        );
    }
}
