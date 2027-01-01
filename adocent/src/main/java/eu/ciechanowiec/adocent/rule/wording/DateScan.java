package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The recognizable dates of one wording, found once for every question asked about them.
 *
 * <p>Finding them is the costly part, because a date may open with the name of a month in any of its
 * forms, while telling which of them break the convention reads only what was found.
 *
 * @param wording  the text the dates were found in
 * @param language the language whose convention the dates are held to
 * @param dates    the recognizable dates, in the order the text writes them
 */
public record DateScan(CharSequence wording, Language language, List<MatchResult> dates) {

    /*
     * What follows a Polish date whose year the marker closes, and what follows one whose year the
     * word roku closes instead.
     */
    private static final Pattern MARKER = Pattern.compile("(?:[ \\t\\u00A0]|\\{nbsp})++r\\.");

    private static final Pattern WORD_MARKER = Pattern.compile("(?:[ \\t\\u00A0]|\\{nbsp})++roku(?![\\p{L}\\p{N}_])");

    private static final Pattern FOUR_DIGIT_YEAR = Pattern.compile("(?<![0-9])[0-9]{4}$");

    /**
     * Keeps the dates as an immutable list.
     */
    public DateScan {
        dates = List.copyOf(dates);
    }

    /**
     * Finds the recognizable dates of a wording.
     *
     * @param wording  the text to read
     * @param language the language whose convention the dates are held to
     * @return the dates of the text
     */
    public static DateScan of(CharSequence wording, Language language) {
        return new DateScan(wording, language, DateNotation.recognizable(language).matcher(wording).results().toList());
    }

    /**
     * Gives the dates outside the convention of the language.
     *
     * @return source matches for the offending dates
     */
    public List<MatchResult> defects() {
        return this.dates().stream()
            .filter(date -> !DateNotation.partial(date.group(), this.language()) || this.ungrammatical(date)).toList();
    }

    /**
     * Gives Polish full dates and months with years whose year no marker r. closes.
     *
     * <p>Only a date in the Polish notation is read, so a date another rule already reports is not
     * reported twice. A year alone is left as written, because a number cannot reliably be told from
     * a year. A text of another language holds none.
     *
     * @return each date without a marker, ending at its year
     */
    public List<MatchResult> unmarked() {
        return this.yeared().filter(date -> !this.followed(MARKER, date) && !this.followed(WORD_MARKER, date)).toList();
    }

    /**
     * Gives Polish full dates and months with years whose year the word roku closes instead of the
     * marker r. A text of another language holds none.
     *
     * @return each such date, ending at its year, without the word that follows it
     */
    public List<MatchResult> worded() {
        return this.yeared().filter(date -> this.followed(WORD_MARKER, date)).toList();
    }

    private Stream<MatchResult> yeared() {
        return this.dates().stream()
            .filter(_ -> this.language() == Language.POLISH)
            .filter(date -> FOUR_DIGIT_YEAR.matcher(date.group()).find())
            .filter(date -> DateNotation.partial(date.group(), Language.POLISH))
            .filter(date -> PolishDateGrammar.accepts(this.wording(), date));
    }

    private boolean ungrammatical(MatchResult date) {
        return this.language() == Language.POLISH && !PolishDateGrammar.accepts(this.wording(), date);
    }

    private boolean followed(Pattern marker, MatchResult date) {
        return marker.matcher(this.wording()).region(date.end(), this.wording().length()).lookingAt();
    }
}
