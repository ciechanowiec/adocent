package eu.ciechanowiec.adocent.rule.wording;

import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * Explicit clock expressions whose missing zone can be distinguished from a score or duration.
 */
public record TimeNotation() {

    /**
     * Existing offset and named-zone forms, including common abbreviations and nested region names.
     */
    public static final String ZONE
        = "(?:(?:UTC|GMT)(?:[+-]\\d{2}:?\\d{2})?|Z|CET|CEST|EET|EEST|WET|WEST"
            + "|EST|EDT|CST|CDT|MST|MDT|PST|PDT|[+-]\\d{2}:?\\d{2}"
            + "|[A-Za-z_]+(?:/[A-Za-z_+-]+)+)";

    private static final String CLOCK = "(?:[01]?\\d|2[0-3]):[0-5]\\d(?::[0-5]\\d)?";

    private static final String MERIDIEM = "(?:1[0-2]|0?[1-9])(?::[0-5]\\d)?[ \\t]*(?i:a\\.?m\\.?|p\\.?m\\.?)";

    private static final Pattern CANDIDATE = Pattern.compile(
        "(?U)(?<![\\p{Alnum}_/:.-])(?:(?i:at|o|godz\\.|godzinie|time:|czas:)\\s+"
            + CLOCK + "(?:[ \\t]*(?i:a\\.?m\\.?|p\\.?m\\.?))?|" + MERIDIEM + ")"
            + "(?![\\p{Alnum}_/:]|[.-]\\p{Alnum})"
    );

    private static final Pattern ZONED = Pattern.compile(
        "\\s*(?:" + ZONE + "|\\(\\s*" + ZONE + "\\s*\\))(?![\\p{L}\\p{N}_/+-])"
    );

    private static final Pattern OTHER_ROLE = Pattern.compile(
        "(?iu)\\b(?:score|ratio|duration|wynik|stosunek|czas trwania)"
            + "(?:\\s+(?:is|was|stood|stands|remains|remained|jest|był))?(?:\\s+(?:fixed|set))?\\s+$"
    );

    /**
     * Finds clock expressions that explicitly identify a time of day but supply no zone.
     *
     * @param wording the authored text
     * @return the unzoned expressions, including their clock-introducing words
     */
    public static List<MatchResult> defects(String wording) {
        return CANDIDATE.matcher(wording).results()
            .filter(match -> !OTHER_ROLE.matcher(wording.substring(0, match.start())).find())
            .filter(match -> !ZONED.matcher(wording.substring(match.end())).lookingAt()).toList();
    }
}
