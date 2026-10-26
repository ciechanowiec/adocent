package eu.ciechanowiec.adocent.notation;

import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.experimental.UtilityClass;

/**
 * The syntactic spelling of a designation, including readable malformed superscripts.
 */
@UtilityClass
final class LegalDesignation {

    private static final String RAISED = "⁰¹²³⁴⁵⁶⁷⁸⁹";

    private static final Pattern UNICODE = Pattern.compile("[" + RAISED + "]+");

    private static final Pattern INSERTION = Pattern.compile("(?<=[0-9])(?:\\(([0-9]+)\\)|\\.([0-9]+))");

    static final String ATOM = "(?:[0-9]+(?:\\^[0-9]+\\^|[" + RAISED + "]+|\\([0-9]+\\)|\\.[0-9]+)?"
        + "[a-z]?|" + PolishLegalNotation.ordinalPattern() + "|[a-z]{1,2})\\)?(?![\\p{L}\\p{N}_^])";

    static final String CONTINUATION = "(?:\\s*-\\s*|\\s*,\\s*|\\s+"
        + PolishLegalNotation.alternatives(PolishLegalNotation.listJoins()) + "\\s+)";

    private static final Pattern ATOMS = Pattern.compile(ATOM);

    /**
     * Canonicalizes notation while retaining every digit of the identifier.
     *
     * @param text the designation or list of designations
     * @return the same identifiers with caret superscripts and bare reference endings
     */
    static String canonical(String text) {
        String raised = UNICODE.matcher(text).replaceAll(
            match -> "^" + match.group().chars().mapToObj(character -> Integer.toString(RAISED.indexOf(character)))
                .collect(Collectors.joining()) + "^"
        );
        String inserted = INSERTION.matcher(raised).replaceAll(
            match -> "^" + Optional.ofNullable(match.group(1)).orElseGet(() -> match.group(2)) + "^"
        );
        return ATOMS.matcher(inserted).replaceAll(match -> match.group().replace(")", ""));
    }
}
