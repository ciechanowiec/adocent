package eu.ciechanowiec.adocent.convert.docx.writer.code;

import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;

/**
 * The styles code is set in, carried by every converted document whose reference document lacks them.
 *
 * <p>The styles are the paragraph style of a code block, as adocent carries it, and a character style
 * for each kind of token highlighted code is split into, as the theme of the code draws it. Each is
 * written after the styles of the reference document, and only where the reference document does not
 * define a style of the same identifier itself.
 */
@UtilityClass
public final class CodeStyles {

    private static final String RESOURCE = "/embedded/conversion/code-styles.txt";

    private static final Pattern IDENTITY = Pattern.compile("w:styleId=\"([^\"]+)\"");

    private static final String COMMENT = "#";

    /**
     * Writes the code styles a reference document lacks.
     *
     * @param defined the identifiers of the styles the reference document defines
     * @param tokens  the character styles of the tokens, one style each
     * @return the styles it lacks, the paragraph style first and the token styles in their order
     */
    public static String missing(Set<String> defined, List<String> tokens) {
        return Stream.concat(
            new CarriedResource(RESOURCE).text().lines().filter(line -> !line.startsWith(COMMENT)), tokens.stream()
        ).filter(style -> !defined.contains(identity(style))).collect(Collectors.joining());
    }

    private static String identity(String style) {
        return IDENTITY.matcher(style).results().map(found -> found.group(1)).findFirst().orElse("");
    }
}
