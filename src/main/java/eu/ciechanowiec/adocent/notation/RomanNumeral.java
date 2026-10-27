package eu.ciechanowiec.adocent.notation;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Canonical Roman notation without an arbitrary upper bound on repeated thousands.
 *
 * @param written the numeral exactly as written
 */
public record RomanNumeral(String written) {

    private static final String GRAMMAR = "(?=[IVXLCDM])M*(?:CM|CD|D?C{0,3})(?:XC|XL|L?X{0,3})(?:IX|IV|V?I{0,3})";

    private static final Pattern CANONICAL = Pattern.compile(GRAMMAR);

    /**
     * Gives the canonical uppercase grammar for a complete Roman component.
     *
     * @return the grammar, which cannot match an empty numeral
     */
    public static String grammar() {
        return GRAMMAR;
    }

    /**
     * Checks the numeral's form independently of a separate capitalization check.
     *
     * @return whether the letters have canonical Roman order and repetition
     */
    public boolean valid() {
        return CANONICAL.matcher(this.written().toUpperCase(Locale.ROOT)).matches();
    }
}
