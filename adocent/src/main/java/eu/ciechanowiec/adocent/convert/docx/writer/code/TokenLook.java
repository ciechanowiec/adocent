package eu.ciechanowiec.adocent.convert.docx.writer.code;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * How a theme draws one type of token, read from the declarations the theme renders for it.
 *
 * <p>The declarations read are the color, the background color, bold weight, italic style and
 * underlining. Any other declaration says nothing a character style can carry and is not read. A
 * color is a hexadecimal one, of three or six digits.
 *
 * @param emphases   the run properties of the weight, the style and the decoration, in the order a
 *                   run carries them
 * @param color      the color, as six small hexadecimal digits, or nothing when the theme sets none
 * @param background the background color, as six small hexadecimal digits, or nothing when the
 *                   theme sets none
 */
public record TokenLook(List<String> emphases, Optional<String> color, Optional<String> background) {

    private static final Pattern DECLARATION = Pattern.compile("\\s*([a-z-]+)\\s*:\\s*(.*?)\\s*");

    private static final Pattern HEXADECIMAL = Pattern.compile("#([0-9a-fA-F]{3}|[0-9a-fA-F]{6})");

    private static final int SHORT = 3;

    private static final List<Declaration> EMPHASES = List.of(
        new Declaration("font-weight", "bold"), new Declaration("font-style", "italic"),
        new Declaration("text-decoration", "underline")
    );

    private static final List<String> PROPERTIES = List.of("<w:b />", "<w:i />", "<w:u w:val=\"single\" />");

    /**
     * Copies the emphases so that the look holds what it was given and nothing reaches them after.
     */
    public TokenLook {
        emphases = List.copyOf(emphases);
    }

    /**
     * Reads the declarations a theme renders for one type of token.
     *
     * @param declarations the declarations, joined by semicolons
     * @param theme        the name of the theme, as an error names it
     * @return the look of the token type
     * @throws FailedRunException when the theme sets a color that is no hexadecimal color
     */
    public static TokenLook of(String declarations, String theme) {
        List<Declaration> read = Arrays.stream(declarations.split(";")).map(DECLARATION::matcher)
            .filter(Matcher::matches).map(found -> new Declaration(found.group(1), found.group(2))).toList();
        List<String> emphases = EMPHASES.stream().filter(read::contains)
            .map(emphasis -> PROPERTIES.get(EMPHASES.indexOf(emphasis))).toList();
        return new TokenLook(emphases, color(read, "color", theme), color(read, "background-color", theme));
    }

    /**
     * Gives the look the token type is drawn with inside a block drawn with the look of plain text.
     *
     * @param plain the look of plain text
     * @return the look, with the color of plain text where it sets none, and no background where its
     *         background is that of plain text
     */
    public TokenLook over(TokenLook plain) {
        Optional<String> drawn = this.background().filter(own -> !plain.background().equals(Optional.of(own)));
        return new TokenLook(this.emphases(), this.color().or(plain::color), drawn);
    }

    /**
     * Writes the run properties of the look.
     *
     * @return the properties, nothing when the look sets none
     */
    public String properties() {
        return String.join("", this.emphases())
            + this.color().map("<w:color w:val=\"%s\" />"::formatted).orElse("")
            + this.background().map("<w:shd w:val=\"clear\" w:fill=\"%s\" />"::formatted).orElse("");
    }

    private static Optional<String> color(List<Declaration> read, String property, String theme) {
        return read.stream().filter(declaration -> declaration.property().equals(property))
            .map(Declaration::value).findFirst().map(value -> hexadecimal(value, theme));
    }

    private static String hexadecimal(String value, String theme) {
        Matcher digits = HEXADECIMAL.matcher(value);
        if (!digits.matches()) {
            throw new FailedRunException(
                "The Rouge theme %s sets the color %s, which is no hexadecimal color".formatted(theme, value)
            );
        }
        String found = digits.group(1).toLowerCase(Locale.ROOT);
        return found.length() == SHORT ? found.replaceAll("(.)", "$1$1") : found;
    }

    /**
     * One declaration a theme renders, such as font-weight: bold.
     *
     * @param property the property declared
     * @param value    the value it is declared with
     */
    private record Declaration(String property, String value) {
    }
}
