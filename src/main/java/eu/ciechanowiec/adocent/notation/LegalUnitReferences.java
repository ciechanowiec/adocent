package eu.ciechanowiec.adocent.notation;

import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Numeric legal unit identifiers, including the ranges and lists governed by their labels.
 *
 * <p>The identifier may carry an AsciiDoc or Unicode superscript and up to three suffix letters. Its
 * digits identify a provision, page or item rather than counting things. Recognition does not
 * decide whether the reference uses the preferred legal grammar.
 *
 * @param text the original wording whose offsets the matches retain
 */
public record LegalUnitReferences(CharSequence text) {

    private static final String IDENTIFIER = "\\p{Nd}+(?:\\^\\p{Nd}+\\^|[⁰¹²³⁴⁵⁶⁷⁸⁹]+)?[\\p{Ll}\\p{Lu}]{0,3}"
        + "(?![\\p{L}\\p{M}\\p{N}_^])";

    private static final String JOIN = alternatives(PolishLegalNotation.listJoins());

    private static final String CONTINUATION = "(?:\\s*[-\\x{2013}]\\s*|\\s*,\\s*(?:" + JOIN
        + "\\s+)?|\\s+" + JOIN + "\\s+)";

    private static final Pattern REFERENCE = Pattern.compile(
        "(?U)(?<![\\p{L}\\p{M}\\p{N}_])" + alternatives(PolishLegalNotation.unitLabels())
            + "\\s+" + IDENTIFIER + "(?:" + CONTINUATION + IDENTIFIER + ")*"
    );

    /**
     * Gives complete numeric references without changing their wording or positions.
     *
     * @return the references in source order, including each governing label
     */
    public List<MatchResult> matches() {
        return REFERENCE.matcher(this.text()).results().toList();
    }

    private static String alternatives(List<String> words) {
        return words.stream().map(Pattern::quote).collect(Collectors.joining("|", "(?iu:", ")"));
    }
}
