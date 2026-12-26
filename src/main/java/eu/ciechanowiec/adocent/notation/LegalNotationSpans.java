package eu.ciechanowiec.adocent.notation;

import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Shared company and journal notation that must not be interpreted as act abbreviations.
 *
 * @param text the unmodified wording
 */
public record LegalNotationSpans(String text) {

    private static final Pattern NAME_BEFORE = Pattern.compile("(?U)\\p{Lu}\\p{L}*\\s+$");

    /**
     * Checks whether a candidate lies outside another catalogued kind of legal notation.
     *
     * @param start the candidate start
     * @param end   the candidate end
     * @return whether the candidate is available to act-abbreviation checks
     */
    public boolean outside(int start, int end) {
        Stream<MatchResult> companies = PolishLegalNotation.companyAbbreviations().stream()
            .flatMap(
                form -> Pattern.compile(
                    "(?U)(?<![\\p{L}\\p{N}_])" + spaced(form)
                        + "(?![\\p{L}\\p{N}_])", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
                ).matcher(this.text()).results().filter(
                    match -> match.group().equals(form)
                        || namedCompany(this.text().substring(0, match.start()))
                )
            );
        Stream<MatchResult> journals = LegalSourceCatalog.journals().stream()
            .flatMap(journal -> journal.recognitionPattern().matcher(this.text()).results());
        return new CaseSignatures(this.text()).outside(start, end) && Stream.concat(companies, journals)
            .noneMatch(match -> match.start() <= start && end <= match.end());
    }

    /*
     * A company form follows the company's name, which may be a capitalized word or, in an anonymized
     * publication, an initial or the marker "(...)", as in "O. Sp. z o.o.".
     */
    private static boolean namedCompany(String before) {
        return NAME_BEFORE.matcher(before).find() || AnonymizedNames.endsIn(before);
    }

    private static String spaced(String form) {
        return Pattern.quote(form).replace(" ", "\\E\\s+\\Q");
    }
}
