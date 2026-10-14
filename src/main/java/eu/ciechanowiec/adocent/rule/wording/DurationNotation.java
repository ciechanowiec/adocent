package eu.ciechanowiec.adocent.rule.wording;

import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/**
 * Duration values whose role is established by a source field or explicit prose wording.
 */
@UtilityClass
public final class DurationNotation {

    private static final String UNIT = "(?iu:years?|months?|weeks?|days?|hours?|minutes?|seconds?|milliseconds?"
        + "|lat|lata|rok|roku|miesiąc|miesiące|miesięcy|tydzień|tygodnie|tygodni|dzień|dni"
        + "|godzina|godziny|godzin|godzinę|minuta|minuty|minut|minutę|sekunda|sekundy|sekund|sekundę"
        + "|milisekunda|milisekundy|milisekund|h|min|s|ms)";

    private static final String COMPONENT = "\\d+(?:[.,]\\d+)?";

    private static final Pattern ISO = Pattern.compile(
        "[+-]?P(?!.*[.,]\\d+[YMDHS].*\\d)(?=\\d|T\\d)(?:" + COMPONENT + "W|(?:" + COMPONENT
            + "Y)?(?:" + COMPONENT + "M)?(?:" + COMPONENT + "D)?(?:T(?=\\d)(?:" + COMPONENT
            + "H)?(?:" + COMPONENT + "M)?(?:" + COMPONENT + "S)?)?)"
    );

    private static final Pattern EXPLICIT = Pattern.compile("(?<![\\p{L}_])" + UNIT + "(?![\\p{L}\\p{N}_])");

    private static final String ISO_CANDIDATE = "[+-]?P(?=\\d|T(?:\\d|\\b)|\\b)(?:[0-9A-Z.,]*[0-9A-Z])?";

    private static final Pattern CANDIDATE = Pattern.compile(
        "(?iuU)\\b(?:duration|czas trwania)\\s*:\\s*(?:" + ISO_CANDIDATE
            + "|\\d+(?::\\d+)*(?:[.,]\\d+)?)"
            + "|\\b(?:lasted|trwał|trwała|trwało)\\s+\\d+(?::\\d+)*(?:[.,]\\d+)?(?=\\s|[.!?;]|$)"
    );

    private static final Pattern INTRODUCTION = Pattern.compile(
        "(?iu)^(?:(?:duration|czas trwania)\\s*:\\s*|(?:lasted|trwał|trwała|trwało)\\s+)"
    );

    private static final Pattern FOLLOWING_UNIT = Pattern.compile(
        "(?:\\s*|-)(?:(?iu:calendar|business|working)\\s+)?" + UNIT + "(?![\\p{L}\\p{N}_])"
    );

    /**
     * Accepts ISO duration notation or wording that explicitly names temporal units.
     *
     * @param value the complete supplied value
     * @return whether the duration has explicit units
     */
    public static boolean accepts(CharSequence value) {
        return ISO.matcher(value).matches() || EXPLICIT.matcher(value).find();
    }

    /**
     * Finds explicit duration labels and elapsed-time clauses with a missing or clock-only unit.
     *
     * @param wording the authored text
     * @return the reliably identified nonconforming durations
     */
    public static List<MatchResult> defects(String wording) {
        return CANDIDATE.matcher(wording).results()
            .filter(match -> !accepts(INTRODUCTION.matcher(match.group()).replaceFirst("").strip()))
            .filter(match -> !FOLLOWING_UNIT.matcher(wording.substring(match.end())).lookingAt()).toList();
    }
}
