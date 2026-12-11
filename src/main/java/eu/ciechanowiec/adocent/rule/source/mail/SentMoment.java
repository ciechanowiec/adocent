package eu.ciechanowiec.adocent.rule.source.mail;

import eu.ciechanowiec.adocent.facts.Language;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * When a message was sent, as its {@code Date} header writes it.
 *
 * <p>The header is read the way the mail standard writes a date: an optional weekday, the day, the
 * abbreviated English month, the year, the hour and minute with optional seconds, and the zone. A
 * two-digit year is read the way the standard says an obsolete one is, and so is a named North
 * American zone, universal time written {@code UT} or {@code GMT}, and {@code -0000}, which is
 * universal time whose local offset is unknown. A comment is dropped. Anything else, including a
 * military zone letter, whose meaning the standard itself says was confused, and a date or time the
 * calendar does not have, gives no moment, because no instant can be read from it without a guess.
 *
 * @param instant the instant the message was sent
 * @param offset  the offset the header writes the instant in
 * @param seconds whether the header writes the seconds
 */
public record SentMoment(Instant instant, ZoneOffset offset, boolean seconds) {

    private static final Pattern WRITTEN = Pattern.compile(
        "(?:(?:mon|tue|wed|thu|fri|sat|sun)\\s*,\\s*)?(?<day>[0-9]{1,2})\\s+"
            + "(?<month>jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)\\s+(?<year>[0-9]{2,4})\\s+"
            + "(?<hour>[0-9]{1,2}):(?<minute>[0-9]{2})(?::(?<second>[0-9]{2}))?\\s+"
            + "(?<zone>[+-][0-9]{4}|ut|gmt|edt|est|cdt|cst|mdt|mst|pdt|pst)",
        Pattern.CASE_INSENSITIVE
    );

    private static final Pattern COMMENT = Pattern.compile("\\([^()]*\\)");

    private static final List<String> MONTHS = List.of(
        "jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec"
    );

    private static final Map<String, Integer> ZONES = Map.of(
        "ut", 0, "gmt", 0, "edt", -4, "est", -5, "cdt", -5, "cst", -6, "mdt", -6, "mst", -7, "pdt", -7, "pst", -8
    );

    private static final int SIGNED_HOURS = 3;

    private static final int PIVOT = 50;

    private static final int NINETEEN_HUNDRED = 1900;

    private static final int TWO_THOUSAND = 2000;

    private static final int SHORT_YEAR = 2;

    private static final int WHOLE_YEAR = 4;

    /**
     * Reads the moment a {@code Date} header writes.
     *
     * @param written the value of the header
     * @return the moment, absent when the header writes no date and time this reading can place
     */
    public static Optional<SentMoment> header(String written) {
        Matcher date = WRITTEN.matcher(COMMENT.matcher(written).replaceAll(" ").strip());
        return Stream.of(date).filter(Matcher::matches).map(SentMoment::placed).flatMap(Optional::stream).findFirst();
    }

    /**
     * Writes the moment in the notation of a locator, in the offset and to the precision the header
     * writes it.
     *
     * @return the day, the English month, the year, the time and the offset
     */
    public String described(Language language) {
        LocalDateTime local = LocalDateTime.ofInstant(this.instant(), this.offset());
        String time = this.seconds()
            ? "%02d:%02d:%02d".formatted(local.getHour(), local.getMinute(), local.getSecond())
            : "%02d:%02d".formatted(local.getHour(), local.getMinute());
        String zone = this.offset().getTotalSeconds() == 0 ? "+00:00" : this.offset().getId();
        boolean polish = language == Language.POLISH;
        String month = WrittenTime.MONTHS.get(local.getMonthValue() - 1 + (polish ? MONTHS.size() : 0));
        return (polish ? "%d %s %d r. %s %s" : "%d %s %d %s %s").formatted(
            local.getDayOfMonth(), month, local.getYear(), time, zone
        );
    }

    /**
     * Writes the day and the minute of the moment the way an archived message is named, in the offset
     * the header writes it, so the name shows the clock the header shows.
     *
     * @return the year, month, day, hour and minute, as in {@code 2026-09-22-1405}
     */
    public String stamp() {
        LocalDateTime local = LocalDateTime.ofInstant(this.instant(), this.offset());
        return "%04d-%02d-%02d-%02d%02d".formatted(
            local.getYear(), local.getMonthValue(), local.getDayOfMonth(), local.getHour(), local.getMinute()
        );
    }

    private static Optional<SentMoment> placed(Matcher date) {
        String zone = date.group("zone").toLowerCase(Locale.ROOT);
        Optional<String> second = Optional.ofNullable(date.group("second"));
        try {
            LocalDateTime local = LocalDateTime.of(
                year(date.group("year")), MONTHS.indexOf(date.group("month").toLowerCase(Locale.ROOT)) + 1,
                Integer.parseInt(date.group("day")), Integer.parseInt(date.group("hour")),
                Integer.parseInt(date.group("minute")), second.map(Integer::parseInt).orElse(0)
            );
            ZoneOffset offset = offset(zone);
            return Optional.of(new SentMoment(local.toInstant(offset), offset, second.isPresent()));
        } catch (DateTimeException _) {
            return Optional.empty();
        }
    }

    /*
     * A numeric zone is its sign, hours and minutes, and a named one is a whole number of hours.
     */
    private static ZoneOffset offset(String zone) {
        return Optional.ofNullable(ZONES.get(zone))
            .map(ZoneOffset::ofHours)
            .orElseGet(
                () -> ZoneOffset.ofHoursMinutes(
                    Integer.parseInt(zone.substring(0, SIGNED_HOURS)),
                    Integer.parseInt(zone.charAt(0) + zone.substring(SIGNED_HOURS))
                )
            );
    }

    /*
     * A two-digit year below fifty is in this century and any other in the last, and a three-digit
     * year is counted from 1900, as the standard reads an obsolete year.
     */
    private static int year(String written) {
        int year = Integer.parseInt(written);
        if (written.length() == WHOLE_YEAR) {
            return year;
        }
        return year + (written.length() == SHORT_YEAR && year < PIVOT ? TWO_THOUSAND : NINETEEN_HUNDRED);
    }
}
