package eu.ciechanowiec.adocent.rule.source.mail;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;

/**
 * A time a message was sent at, as an author writes it: the day, the full month name in English or in
 * the Polish genitive, the four-digit year, the time to the minute or to the second, and the zone.
 *
 * <p>The zone is an offset, universal time written {@code UTC}, {@code GMT} or {@code Z} with or
 * without an offset after it, or a region name the runtime's time-zone rules know. An abbreviation
 * such as {@code CEST} is not read, because it names no instant without a guess, and neither is a
 * time written without a zone. A time a region's clocks skip names no instant, and a time they repeat
 * names both instants.
 *
 * @param instants the instants the time names, none when the region skips that time
 * @param seconds  whether the time writes the seconds
 */
public record WrittenTime(List<Instant> instants, boolean seconds) {

    /**
     * The zone a written time closes with.
     */
    public static final String ZONE = "Z|(?:UTC|GMT)(?:[+-][0-9]{2}:?[0-9]{2})?|[+-][0-9]{2}:?[0-9]{2}"
        + "|[A-Za-z_]+(?:/[A-Za-z0-9_+-]+)+";

    /**
     * The month names a written time reads, the English ones first and the Polish genitive ones
     * after them in the same order.
     */
    static final List<String> MONTHS = List.of(
        "January", "February", "March", "April", "May", "June", "July", "August", "September", "October",
        "November", "December", "stycznia", "lutego", "marca", "kwietnia", "maja", "czerwca", "lipca", "sierpnia",
        "września", "października", "listopada", "grudnia"
    );

    /**
     * The written form, with the named groups {@code day}, {@code month}, {@code year}, {@code hour},
     * {@code minute}, {@code second} and {@code zone}.
     */
    static final String FORM = "(?<day>[1-9]|[12][0-9]|3[01]) (?<month>" + String.join("|", MONTHS)
        + ") (?<year>[0-9]{4}) (?<hour>[01][0-9]|2[0-3]):(?<minute>[0-5][0-9])(?::(?<second>[0-5][0-9]))? "
        + "(?<zone>" + ZONE + ")";

    private static final int YEAR_MONTHS = 12;

    private static final long MINUTE = 60;

    public WrittenTime {
        instants = List.copyOf(instants);
    }

    /**
     * Reads the time a match holds, as {@link #FORM} or a notation with the same named groups writes
     * it.
     *
     * @param match the match, carrying the named groups of the form
     * @return the time, absent when it names a date the calendar does not have or a zone the runtime
     *         does not know
     */
    public static Optional<WrittenTime> of(MatchResult match) {
        Optional<String> second = Optional.ofNullable(match.group("second"));
        try {
            LocalDateTime local = LocalDateTime.of(
                Integer.parseInt(match.group("year")), MONTHS.indexOf(match.group("month")) % YEAR_MONTHS + 1,
                Integer.parseInt(match.group("day")), Integer.parseInt(match.group("hour")),
                Integer.parseInt(match.group("minute")), second.map(Integer::parseInt).orElse(0)
            );
            List<Instant> instants = ZoneId.of(match.group("zone"))
                .getRules()
                .getValidOffsets(local)
                .stream()
                .map(local::toInstant)
                .toList();
            return Optional.of(new WrittenTime(instants, second.isPresent()));
        } catch (DateTimeException _) {
            return Optional.empty();
        }
    }

    /**
     * Says whether a message was sent at this time.
     *
     * <p>The two times are compared to the coarser of their precisions: to the second only when both
     * write the seconds, and otherwise to the minute.
     *
     * @param sent when the message says it was sent
     * @return whether one of the instants this time names is that instant
     */
    public boolean names(SentMoment sent) {
        boolean exact = this.seconds() && sent.seconds();
        return this.instants()
            .stream()
            .anyMatch(
                named -> exact
                    ? named.equals(sent.instant())
                    : minute(named) == minute(sent.instant())
            );
    }

    private static long minute(Instant instant) {
        return Math.floorDiv(instant.getEpochSecond(), MINUTE);
    }
}
