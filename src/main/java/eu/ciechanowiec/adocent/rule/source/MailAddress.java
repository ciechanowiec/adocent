package eu.ciechanowiec.adocent.rule.source;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The message of an archived thread that a locator names by its sender and timestamp.
 *
 * <p>A locator is read as a message address only when it is written exactly in the form the
 * guideline's "a sender and timestamp" takes here: the sender, as an address or as a display name
 * followed by the address in angle brackets, then a comma and a space, then the day, the full month
 * name in English or in the Polish genitive, the four-digit year, the time to the minute or to the
 * second, and the zone. The zone is an offset, universal time written {@code UTC}, {@code GMT} or
 * {@code Z} with or without an offset after it, or a region name the runtime's time-zone rules know.
 * Every other locator is not read at all, so an author who addresses a message some other way is
 * never asked for this form, and no zone is ever guessed for a time written without one.
 *
 * <p>A time a region's clocks skip names no instant, and a time they repeat names both instants.
 *
 * @param sender   the sender the locator names
 * @param instants the instants the timestamp names, none when the region skips that time
 * @param seconds  whether the timestamp writes the seconds
 */
record MailAddress(Mailbox sender, List<Instant> instants, boolean seconds) {

    private static final List<String> MONTHS = List.of(
        "January", "February", "March", "April", "May", "June", "July", "August", "September", "October",
        "November", "December", "stycznia", "lutego", "marca", "kwietnia", "maja", "czerwca", "lipca", "sierpnia",
        "września", "października", "listopada", "grudnia"
    );

    private static final Pattern FORM = Pattern.compile(
        "(?<sender>.+), (?<day>[1-9]|[12][0-9]|3[01]) (?<month>" + String.join("|", MONTHS) + ") (?<year>[0-9]{4}) "
            + "(?<hour>[01][0-9]|2[0-3]):(?<minute>[0-5][0-9])(?::(?<second>[0-5][0-9]))? "
            + "(?<zone>Z|(?:UTC|GMT)(?:[+-][0-9]{2}:?[0-9]{2})?|[+-][0-9]{2}:?[0-9]{2}"
            + "|[A-Za-z_]+(?:/[A-Za-z0-9_+-]+)+)",
        Pattern.DOTALL
    );

    private static final int YEAR_MONTHS = 12;

    private static final long MINUTE = 60;

    MailAddress {
        instants = List.copyOf(instants);
    }

    /**
     * Reads the message address a locator writes.
     *
     * @param locator the locator as it was written
     * @return the address, absent when the locator is not written as one, names a date the calendar
     *         does not have or names a zone the runtime does not know
     */
    static Optional<MailAddress> read(String locator) {
        Matcher written = FORM.matcher(locator.strip());
        return Stream.of(written)
            .filter(Matcher::matches)
            .flatMap(match -> Mailbox.written(match.group("sender")).flatMap(sender -> timed(match, sender)).stream())
            .findFirst();
    }

    /**
     * Says whether a message of the thread is the one this address names.
     *
     * @param message the message
     * @return whether the message has the sender named and was sent at the time named
     */
    boolean names(MailMessage message) {
        return message.sender().filter(this.sender()::covers).isPresent()
            && message.sent().filter(this::sentAt).isPresent();
    }

    /*
     * The two times are compared to the coarser of their precisions: to the second only when both
     * write the seconds, and otherwise to the minute.
     */
    private boolean sentAt(SentMoment sent) {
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

    private static Optional<MailAddress> timed(Matcher match, Mailbox sender) {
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
            return Optional.of(new MailAddress(sender, instants, second.isPresent()));
        } catch (DateTimeException _) {
            return Optional.empty();
        }
    }
}
