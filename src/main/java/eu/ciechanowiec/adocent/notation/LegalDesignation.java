package eu.ciechanowiec.adocent.notation;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.experimental.UtilityClass;

/**
 * The syntactic spelling of a designation, including readable malformed superscripts.
 */
@UtilityClass
final class LegalDesignation {

    static final String RAISED = "⁰¹²³⁴⁵⁶⁷⁸⁹";

    static final String ATOM = "(?:[0-9]+(?:\\^[0-9]+\\^|[" + RAISED + "]+|\\([0-9]+\\)|\\.[0-9]+)?"
        + "(?:[a-zA-Z]{1,3}|" + spacedSuffix() + ")?|" + PolishLegalNotation.ordinalPattern()
        + "|[a-z]{1,2})\\)?(?![\\p{L}\\p{N}_^])";

    static final String CONTINUATION = "(?:\\s*-\\s*|\\s*,\\s*|\\s+"
        + PolishLegalNotation.alternatives(PolishLegalNotation.listJoins()) + "\\s+)";

    private static final Pattern UNICODE = Pattern.compile("[" + RAISED + "]+");

    private static final Pattern INSERTION = Pattern.compile("(?<=[0-9])(?:\\(([0-9]+)\\)|\\.([0-9]+))");

    private static final Pattern ATOMS = Pattern.compile(ATOM);

    private static final Pattern SUFFIX = Pattern.compile(
        "(?<=[0-9^])(?:\\h+(?!" + joins() + "(?!\\p{L})))?([a-zA-Z]{1,3})(?![\\p{L}\\p{N}])"
    );

    /**
     * Canonicalizes notation while retaining every digit of the identifier.
     *
     * @param text the designation or list of designations
     * @return the same identifiers with caret superscripts, attached lowercase suffix letters and bare
     *         reference endings
     */
    static String canonical(String text) {
        String raised = UNICODE.matcher(text).replaceAll(
            match -> "^" + match.group().chars().mapToObj(character -> Integer.toString(RAISED.indexOf(character)))
                .collect(Collectors.joining()) + "^"
        );
        String inserted = INSERTION.matcher(raised).replaceAll(
            match -> "^" + Optional.ofNullable(match.group(1)).orElseGet(() -> match.group(2)) + "^"
        );
        String attached = SUFFIX.matcher(inserted).replaceAll(
            match -> match.group(1).toLowerCase(Locale.ROOT)
        );
        return ATOMS.matcher(attached).replaceAll(match -> match.group().replace(")", ""));
    }

    /*
     * A spaced suffix, as in "art. 14 na k.s.h.", is read only before an act abbreviation or a range
     * hyphen, because short words such as "do" or "na" also follow a designation in ordinary prose.
     */
    private static String spacedSuffix() {
        return "\\h+(?!" + joins() + "(?!\\p{L}))[a-z]{1,3}"
            + "(?=\\h*-|\\h+\\p{Ll}(?:\\.\\p{Ll})+\\.?(?![\\p{L}\\p{N}]))";
    }

    private static String joins() {
        return PolishLegalNotation.alternatives(PolishLegalNotation.listJoins());
    }
}
