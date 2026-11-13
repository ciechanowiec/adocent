package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;

/**
 * Named-month date notation shared by prose and typed bibliography fields.
 *
 * <p>Recognition is deliberately broader than acceptance: a recognizable numeric or abbreviated
 * date receives one finding, while a number that carries no date shape is left alone. This is a
 * notation check, not a calendar or historical-accuracy check.
 */
@UtilityClass
public final class DateNotation {

    private static final String MONTH = "January|February|March|April|May|June|July|August"
        + "|September|October|November|December";

    private static final String RECOGNIZED_MONTH = "Jan(?:uary)?|Feb(?:ruary)?|Mar(?:ch)?|Apr(?:il)?|May"
        + "|June?|July?|Aug(?:ust)?|Sep(?:t(?:ember)?)?|Oct(?:ober)?|Nov(?:ember)?|Dec(?:ember)?";

    private static final String POLISH_DAY_MONTH = "stycznia|lutego|marca|kwietnia|maja|czerwca|lipca"
        + "|sierpnia|września|października|listopada|grudnia";

    private static final String POLISH_MONTH = "styczeń|luty|marzec|kwiecień|maj|czerwiec|lipiec"
        + "|sierpień|wrzesień|październik|listopad|grudzień"
        + "|styczniu|lutym|marcu|kwietniu|maju|czerwcu|lipcu|sierpniu|wrześniu|październiku|listopadzie|grudniu"
        + "|styczniem|marcem|kwietniem|majem|czerwcem|lipcem|sierpniem|wrześniem|październikiem|listopadem|grudniem"
        + "|styczniowi|lutemu|marcowi|kwietniowi|majowi|czerwcowi|lipcowi"
        + "|sierpniowi|wrześniowi|październikowi|listopadowi|grudniowi"
        + "|" + POLISH_DAY_MONTH;

    private static final String POLISH_RECOGNIZED_MONTH = POLISH_MONTH
        + "|sty|stycz|lut|mar|kw|kwi|cze|czerw|lip|sie|sierp|wrz|paź|paźdz|lis|list|gru|grudz";

    private static final String GAP = "(?:[ \\t]+|[ \\t]*\\n[ \\t]*)";

    private static final String DAY = "(?:[1-9]|[12][0-9]|3[01])";

    private static final String FULL = DAY + GAP + "(?:" + MONTH + ")" + GAP + "[0-9]{4}";

    private static final Pattern PARTIAL_DATE = Pattern.compile(
        "(?:" + FULL + "|(?:" + MONTH + ")" + GAP + "[0-9]{4}|[0-9]{4})"
    );

    /**
     * Existing offset and named-zone forms, including common abbreviations and nested region names.
     */
    private static final String ZONE
        = "(?:(?:UTC|GMT)(?:[+-]\\d{2}:?\\d{2})?|Z|CET|CEST|EET|EEST|WET|WEST"
            + "|EST|EDT|CST|CDT|MST|MDT|PST|PDT|[+-]\\d{2}:?\\d{2}"
            + "|[A-Za-z_]+(?:/[A-Za-z_+-]+)+)";

    private static final Pattern MOMENT = Pattern.compile(
        FULL + " \\d{2}:\\d{2}(?::\\d{2})? ?" + ZONE
    );

    private static final String POLISH_YEAR = "[0-9]{4}(?:[ \\t]+(?:r\\.|roku))?";

    private static final String POLISH_FULL = DAY + GAP + "(?:" + POLISH_DAY_MONTH + ")" + GAP + POLISH_YEAR;

    private static final Pattern POLISH_PARTIAL_DATE = Pattern.compile(
        "(?:" + POLISH_FULL + "|(?iu:" + POLISH_MONTH + ")" + GAP + POLISH_YEAR + "|" + POLISH_YEAR + ")"
    );

    private static final Pattern POLISH_MOMENT = Pattern.compile(
        POLISH_FULL + " \\d{2}:\\d{2}(?::\\d{2})? ?" + ZONE
    );

    /*
     * The one form a typed Polish value writes a full date or a month and year in: the year closed
     * by the marker r. A year alone keeps both of its forms.
     */
    private static final String POLISH_MARKED_YEAR = "[0-9]{4}[ \\t]+r\\.";

    private static final String POLISH_MARKED_FULL = "%s%s(?:%s)%s%s"
        .formatted(DAY, GAP, POLISH_DAY_MONTH, GAP, POLISH_MARKED_YEAR);

    private static final Pattern POLISH_MARKED_DATE = Pattern.compile(
        "(?:%s|(?iu:%s)%s%s|%s)".formatted(POLISH_MARKED_FULL, POLISH_MONTH, GAP, POLISH_MARKED_YEAR, POLISH_YEAR)
    );

    private static final Pattern POLISH_MARKED_MOMENT = Pattern.compile(
        POLISH_MARKED_FULL + " \\d{2}:\\d{2}(?::\\d{2})? ?" + ZONE
    );

    /*
     * What follows a Polish date whose year the marker closes, and what follows one whose year the
     * word roku closes instead.
     */
    private static final Pattern MARKER = Pattern.compile("(?:[ \\t\\u00A0]|\\{nbsp})+r\\.");

    private static final Pattern WORD_MARKER = Pattern.compile("(?:[ \\t\\u00A0]|\\{nbsp})+roku(?![\\p{L}\\p{N}_])");

    private static final Pattern FOUR_DIGIT_YEAR = Pattern.compile("(?<![0-9])[0-9]{4}$");

    private static final String ANY_MONTH = RECOGNIZED_MONTH + "|" + POLISH_RECOGNIZED_MONTH;

    private static final String DAY_MONTH = ANY_MONTH + "|(?-i:I|II|III|IV|V|VI|VII|VIII|IX|X|XI|XII)";

    private static final String GIVEN_DAY = "0*\\d{1,2}(?:st|nd|rd|th|\\.)?";

    private static final String GIVEN_YEAR = "\\d{2,4}";

    private static final String NUMERIC_DAY = "\\d{4}-\\d{2}-\\d{2}"
        + "|\\d{1,2}[./-]\\d{1,2}[./-]\\d{4}|\\d{4}[./]\\d{1,2}[./]\\d{1,2}"
        + "|\\d{1,2}/\\d{1,2}/\\d{2}";

    private static final Pattern ENGLISH_CANDIDATE = candidate(RECOGNIZED_MONTH);

    private static final Pattern POLISH_CANDIDATE = candidate(ANY_MONTH);

    /* A Polish abbreviation such as "list" must not turn an English price list into a date. */
    private static Pattern candidate(String partialMonth) {
        return Pattern.compile(
            "(?iuU)(?<![\\p{Alnum}/.-])(?<!\\p{Alnum}_)(?:"
                + NUMERIC_DAY + "|\\d{4}-(?:0[1-9]|1[0-2])"
                + "|" + GIVEN_DAY + GAP + "(?:" + DAY_MONTH + ")\\.?,?" + GAP + GIVEN_YEAR
                + "|(?:" + partialMonth + ")\\.?" + GAP + GIVEN_DAY + ",?" + GAP + GIVEN_YEAR
                + "|(?:" + partialMonth + ")\\.?" + GAP + GIVEN_YEAR
                + ")(?!_\\p{Alnum})(?:(?!\\p{Alnum}|\\.[A-Za-z]|[/-])|(?=T\\d{2}:))"
        );
    }

    /**
     * Recognizes a written day and month, with an optional year, or an existing numeric date form.
     *
     * @return a Polish date pattern that preserves notation rather than correcting its date
     */
    public static String polishDayPattern() {
        return "(?:" + NUMERIC_DAY + "|" + GIVEN_DAY + "\\s+(?:" + POLISH_DAY_MONTH + ")"
            + "(?:\\s+" + GIVEN_YEAR + "(?![\\p{L}\\p{M}\\p{N}_:])|(?=\\s+\\d{1,2}:)|(?!\\s+\\d)))"
            + "(?:\\s+(?:r\\.|roku))?(?:(?![\\p{L}\\p{M}\\p{N}_/-]|\\.[A-Za-z])|(?=T\\d{2}:))";
    }

    /**
     * Accepts a full date, month and year, or year alone.
     *
     * @param value    the value to check
     * @param language the document's language
     * @return whether the full value uses one of those forms
     */
    public static boolean partial(CharSequence value, Language language) {
        return (language == Language.POLISH ? POLISH_PARTIAL_DATE : PARTIAL_DATE).matcher(value).matches();
    }

    /**
     * Accepts a named-month date and the existing bibliography time notation.
     *
     * @param value    the value to check
     * @param language the document's language
     * @return whether the full value is a date and time
     */
    public static boolean moment(CharSequence value, Language language) {
        return (language == Language.POLISH ? POLISH_MOMENT : MOMENT).matcher(value).matches();
    }

    /**
     * Accepts the one form a typed value writes a date in.
     *
     * <p>A Polish full date or month and year closes its year with the marker r., while recognition
     * of a date elsewhere accepts it without the marker too.
     *
     * @param value    the value to check
     * @param language the document's language
     * @return whether the full value is a full date, a month and year, or a year in that form
     */
    public static boolean typed(CharSequence value, Language language) {
        return language == Language.POLISH ? POLISH_MARKED_DATE.matcher(value).matches() : partial(value, language);
    }

    /**
     * Accepts the one form a typed value writes a date and time in.
     *
     * @param value    the value to check
     * @param language the document's language
     * @return whether the full value is a date and time in that form
     */
    public static boolean typedMoment(CharSequence value, Language language) {
        return language == Language.POLISH ? POLISH_MARKED_MOMENT.matcher(value).matches() : moment(value, language);
    }

    /**
     * Gives a full-date example in the document's language.
     *
     * @param language the document's language
     * @return a correctly written full date
     */
    public static String fullExample(Language language) {
        return language == Language.POLISH ? "31 sierpnia 2028 r." : "31 August 2028";
    }

    /**
     * Gives a month-and-year example in the document's language.
     *
     * @param language the document's language
     * @return a correctly written month and year
     */
    public static String monthExample(Language language) {
        return language == Language.POLISH ? "sierpień 2028 r." : "August 2028";
    }

    /**
     * Finds recognizable dates outside the convention of the document's language.
     *
     * @param wording  the text to read
     * @param language the document's language
     * @return source matches for the offending dates
     */
    public static List<MatchResult> defects(CharSequence wording, Language language) {
        Pattern candidate = language == Language.POLISH ? POLISH_CANDIDATE : ENGLISH_CANDIDATE;
        return candidate.matcher(wording).results()
            .filter(
                match -> {
                    boolean notation = !partial(match.group(), language);
                    boolean grammar = language == Language.POLISH && !PolishDateGrammar.accepts(wording, match);
                    return notation || grammar;
                }
            ).toList();
    }

    /**
     * Finds Polish full dates and months with years whose year no marker r. closes.
     *
     * <p>Only a date in the Polish notation is read, so a date another rule already reports is not
     * reported twice. A year alone is left as written, because a number cannot reliably be told from
     * a year.
     *
     * @param wording the text to read
     * @return each date without a marker, ending at its year
     */
    public static List<MatchResult> unmarked(CharSequence wording) {
        return written(wording).filter(
            match -> !MARKER.matcher(wording).region(match.end(), wording.length()).lookingAt()
                && !WORD_MARKER.matcher(wording).region(match.end(), wording.length()).lookingAt()
        ).toList();
    }

    /**
     * Finds Polish full dates and months with years whose year the word roku closes instead of the
     * marker r.
     *
     * @param wording the text to read
     * @return each such date, ending at its year, without the word that follows it
     */
    public static List<MatchResult> worded(CharSequence wording) {
        return written(wording)
            .filter(match -> WORD_MARKER.matcher(wording).region(match.end(), wording.length()).lookingAt())
            .toList();
    }

    private static Stream<MatchResult> written(CharSequence wording) {
        return POLISH_CANDIDATE.matcher(wording).results()
            .filter(match -> FOUR_DIGIT_YEAR.matcher(match.group()).find())
            .filter(match -> partial(match.group(), Language.POLISH))
            .filter(match -> PolishDateGrammar.accepts(wording, match));
    }
}
