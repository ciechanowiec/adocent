package eu.ciechanowiec.adocent.rule.citation.signal;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.notation.CaseSignatures;
import eu.ciechanowiec.adocent.notation.JournalReferences;
import eu.ciechanowiec.adocent.notation.LegalUnitReferences;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.util.Arrays;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import org.languagetool.AnalyzedToken;

/**
 * Text with numeric forms that do not state an integer count blanked out.
 *
 * <p>A date, a time, a version, a decimal and the year closing a name all contain runs of digits,
 * but none is an integer count. A name ending in a year names one thing, as an event or a programme
 * named after the year it belongs to does, so the year counts nothing and is quoted by no source
 * separately from the name it closes. An opening verb without a noun reading doesn't establish
 * such a name. Ambiguous noun/verb readings and unknown names retain the existing name treatment.
 * Non-counts are blanked rather than removed so that later matches retain their source columns.
 *
 * @param text         the text to mask without changing its length
 * @param decimalComma whether an ambiguous single comma is a decimal separator in authored prose
 */
record NumericCountWording(CharSequence text, boolean decimalComma) {

    private static final String SPACED_INTEGER = "\\p{N}{1,3}(?:[ \\x{00A0}\\x{202F}]\\p{N}{3})+";

    private static final Pattern COMMA_DECIMAL = Pattern.compile(
        "(?<![\\p{L}\\p{N}_,])(?:%s|\\p{N}+),\\p{N}+(?![\\p{L}\\p{N}_]|,\\p{N})".formatted(SPACED_INTEGER)
    );

    private static final Pattern GROUPED_INTEGER = Pattern.compile("\\p{N}{1,3},\\p{N}{3}");

    private static final Pattern YEAR = Pattern.compile(
        "(?<![\\p{L}\\p{N}_./-])[1-9][0-9]{3}\\h*(r\\.)(?![\\p{L}\\p{N}_./-])"
    );

    private static final String MONTH = "(?iu:%s)".formatted(
        String.join(
            "|",
            List.of(
                "January", "February", "March", "April", "May", "June", "July", "August",
                "September", "October", "November", "December", "styczeń", "stycznia", "luty",
                "lutego", "marzec", "marca", "kwiecień", "kwietnia", "maj", "maja", "czerwiec",
                "czerwca", "lipiec", "lipca", "sierpień", "sierpnia", "wrzesień", "września",
                "październik", "października", "listopad", "listopada", "grudzień", "grudnia",
                "styczniu", "lutym", "marcu", "kwietniu", "maju", "czerwcu", "lipcu", "sierpniu",
                "wrześniu", "październiku", "listopadzie", "grudniu"
            )
        )
    );

    private static final Pattern NAMED_YEAR = Pattern.compile(
        "(?U)\\b(\\p{Lu}\\p{L}*(?:-\\p{Lu}\\p{L}*)*)\\s+\\p{N}{4}\\b"
    );

    private static final List<Pattern> NON_COUNTS = List.of(
        Pattern.compile("(?U)\\b\\p{N}{4}-\\p{N}{2}-\\p{N}{2}\\b"),
        Pattern.compile("(?U)\\b\\p{N}{1,2}:\\p{N}{2}(?::\\p{N}{2})?\\b"),
        Pattern.compile("(?U)\\b[vV]?\\p{N}+(?:\\.\\p{N}+)+\\b"),
        Pattern.compile("(?U)\\b\\p{N}{1,3}(?:[, \\x{00A0}\\x{202F}]\\p{N}{3})+\\.\\p{N}+\\b"),
        Pattern.compile("(?U)\\b\\p{L}[\\p{L}\\p{N}_]*-\\p{N}+(?:-[\\p{L}\\p{N}_]+)*\\b"),
        Pattern.compile(
            "(?U)\\b(?:\\p{N}{1,2}\\s+)?%s(?:\\s+\\p{N}{1,2},?)?\\s+\\p{N}{4}\\b"
                .formatted(MONTH)
        )
    );

    /**
     * Gives the text with every non-count numeric form replaced by spaces.
     *
     * @return the masked text, with the same length as the text supplied
     */
    String masked() {
        String written = this.text().toString();
        StringBuilder masked = new StringBuilder(written);
        new LegalUnitReferences(written).matches().forEach(match -> blank(masked, match));
        new CaseSignatures(written).matches().forEach(match -> blank(masked, match));
        new JournalReferences(written).matches().forEach(match -> blank(masked, match));
        YEAR.matcher(written).results().forEach(match -> masked.replace(match.start(1), match.end(1), "  "));
        String normalized = masked.toString();
        NON_COUNTS.stream()
            .flatMap(pattern -> pattern.matcher(normalized).results())
            .forEach(match -> blank(masked, match));
        NAMED_YEAR.matcher(normalized).results()
            .filter(match -> nominalName(match.group(1)))
            .forEach(match -> blank(masked, match));
        COMMA_DECIMAL.matcher(normalized).results()
            .filter(match -> this.decimalComma() || !GROUPED_INTEGER.matcher(match.group()).matches())
            .forEach(match -> blank(masked, match));
        return masked.toString();
    }

    private static boolean nominalName(String word) {
        List<AnalyzedToken> readings = Arrays.stream(Language.values())
            .flatMap(language -> new WordReadings(language).of(word).stream()).toList();
        boolean verb = readings.stream()
            .anyMatch(token -> WordReadings.tagged(token, "verb") || WordReadings.tagged(token, "V"));
        boolean noun = readings.stream()
            .anyMatch(token -> WordReadings.tagged(token, "subst") || WordReadings.tagged(token, "NN"));
        return !verb || noun;
    }

    private static void blank(StringBuilder masked, MatchResult match) {
        masked.replace(match.start(), match.end(), " ".repeat(match.end() - match.start()));
    }
}
