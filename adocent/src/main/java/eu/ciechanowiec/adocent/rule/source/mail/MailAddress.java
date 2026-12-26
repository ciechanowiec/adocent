package eu.ciechanowiec.adocent.rule.source.mail;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The message of an archived thread that a locator names by its sender and timestamp.
 *
 * <p>A locator is read as a message address only when it is written exactly in the form the
 * guideline's "a sender and timestamp" takes here: the sender, as an address or as a display name
 * followed by the address in angle brackets, then a comma and a space, then the timestamp in the one
 * form a {@link WrittenTime} reads. Every other locator is not read at all, so an author who
 * addresses a message some other way is never asked for this form, and no zone is ever guessed for a
 * time written without one.
 *
 * @param sender the sender the locator names
 * @param time   the time the locator names
 */
public record MailAddress(Mailbox sender, WrittenTime time) {

    private static final Pattern FORM = Pattern.compile("(?<sender>.+), " + WrittenTime.FORM, Pattern.DOTALL);

    /**
     * Reads the message address a locator writes.
     *
     * @param locator the locator as it was written
     * @return the address, absent when the locator is not written as one, names a date the calendar
     *         does not have or names a zone the runtime does not know
     */
    public static Optional<MailAddress> read(String locator) {
        Matcher written = FORM.matcher(locator.strip());
        return Stream.of(written)
            .filter(Matcher::matches)
            .flatMap(
                match -> Mailbox.written(match.group("sender"))
                    .flatMap(sender -> WrittenTime.of(match).map(time -> new MailAddress(sender, time)))
                    .stream()
            ).findFirst();
    }

    /**
     * Says whether a message of the thread is the one this address names.
     *
     * @param message the message
     * @return whether the message has the sender named and was sent at the time named
     */
    boolean names(MailMessage message) {
        return message.sender().filter(this.sender()::covers).isPresent()
            && message.sent().filter(this.time()::names).isPresent();
    }
}
