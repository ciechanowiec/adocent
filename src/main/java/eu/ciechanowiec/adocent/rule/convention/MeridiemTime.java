package eu.ciechanowiec.adocent.rule.convention;

import lombok.experimental.UtilityClass;

/**
 * The bounded twelve-hour clock notation shared by the time conventions in both languages.
 *
 * <p>The left boundary excludes a preceding colon or digit, so the minutes of a time cannot be
 * mistaken for its hour. The right boundary keeps a marker out of identifiers and unit names.
 */
@UtilityClass
final class MeridiemTime {

    static final String START = "(?<![\\p{L}\\p{N}_:.])";

    static final String HOUR = "(?:1[0-2]|0?[1-9])(?::[0-5][0-9]){0,2}";

    static final String MARKER = "(?i:[ap]m|[ap]\\.m\\.)";

    static final String END = "(?![\\p{L}\\p{N}_])";
}
