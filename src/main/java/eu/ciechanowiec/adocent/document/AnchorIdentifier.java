package eu.ciechanowiec.adocent.document;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The exact spelling of one anchor identifier, before any naming policy is applied.
 *
 * @param written the identifier without changing its Unicode normalization
 */
public record AnchorIdentifier(String written) {

    /**
     * The character alphabet shared by declarations and one-line local references.
     */
    public static final String TOKEN = "[\\p{L}\\p{M}\\p{N}_:.-]+";

    private static final Pattern NATIVE = Pattern.compile("[\\p{L}_:][\\p{L}\\p{M}\\p{N}_:.-]*");

    private static final Pattern KEBAB = Pattern.compile(
        "[\\p{L}\\p{N}][\\p{L}\\p{M}\\p{N}]*(?:-[\\p{L}\\p{N}][\\p{L}\\p{M}\\p{N}]*)*"
    );

    /**
     * Says whether the spelling can declare an identifier in the supported native syntax.
     *
     * @return whether the identifier starts with a letter, underscore or colon and uses native characters
     */
    public boolean declared() {
        return NATIVE.matcher(this.written()).matches();
    }

    /**
     * Applies the complete lowercase-kebab policy without modifying the identifier.
     *
     * @return whether this is a native identifier written as lowercase hyphen-separated groups
     */
    public boolean kebab() {
        return this.declared() && KEBAB.matcher(this.written()).matches()
            && this.written().equals(this.written().toLowerCase(Locale.ROOT));
    }
}
