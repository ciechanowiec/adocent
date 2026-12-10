package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.host.CarriedResource;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.experimental.UtilityClass;

/**
 * The styles code is set in, carried by every converted document whose reference document lacks them.
 *
 * <p>The styles are the paragraph style of a code block and a character style for each kind of token
 * highlighted code is split into. Each is written as adocent carries it, after the styles of the
 * reference document, and only where the reference document does not define a style of the same
 * identifier itself.
 */
@UtilityClass
final class CodeStyles {

    private static final String RESOURCE = "/embedded/conversion/code-styles.txt";

    private static final Pattern IDENTITY = Pattern.compile("w:styleId=\"([^\"]+)\"");

    private static final String COMMENT = "#";

    /**
     * Writes the code styles a reference document lacks.
     *
     * @param defined the identifiers of the styles the reference document defines
     * @return the styles it lacks, in the order adocent carries them
     */
    static String missing(Set<String> defined) {
        return new CarriedResource(RESOURCE).text().lines()
            .filter(line -> !line.startsWith(COMMENT))
            .filter(style -> !defined.contains(identity(style)))
            .collect(Collectors.joining());
    }

    private static String identity(String style) {
        return IDENTITY.matcher(style).results().map(found -> found.group(1)).findFirst().orElse("");
    }
}
