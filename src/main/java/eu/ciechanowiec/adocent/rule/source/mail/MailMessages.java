package eu.ciechanowiec.adocent.rule.source.mail;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.SourceMailMessage;
import eu.ciechanowiec.adocent.rule.source.locator.Worded;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The text of an archived message in the form a quote is searched for in, with every message of the
 * thread it holds kept where its own text falls in that text.
 *
 * <p>The messages are the message the file holds and every message it encloses, forwarded or
 * gathered into a digest, in the order a reader opening them one inside another meets them. Each
 * message's own text is collapsed as the whole-file search collapses text and is one stretch of the
 * searched text, so the search and a locator naming a message read the same text.
 */
public final class MailMessages {

    private static final int SHOWN = 3;

    private static final int LISTED = 5;

    private final String text;

    private final List<MailMessage> messages;

    private final List<MailMessage> spoken;

    /**
     * Keeps the text of a thread with the places of its messages.
     *
     * @param text     the collapsed text
     * @param messages the messages, in the order their own texts stand in the text
     */
    public MailMessages(String text, List<MailMessage> messages) {
        this.text = text;
        this.messages = List.copyOf(messages);
        this.spoken = this.messages.stream().filter(MailMessage::spoken).toList();
    }

    /**
     * Gives the searched text.
     *
     * @return the collapsed text
     */
    public String text() {
        return this.text;
    }

    /**
     * Gives the messages of the thread.
     *
     * @return the messages, the one the file holds first
     */
    public List<MailMessage> messages() {
        return this.messages;
    }

    /**
     * Says what is wrong with a locator naming a message of the thread, for a quote the thread holds.
     *
     * <p>A locator naming messages that do not carry the quote while other messages do sends the
     * reader to the wrong message. A locator naming no message of the thread is reported only when
     * neither the address it names, in any letter case, nor the display name it writes occurs anywhere
     * in the text, because a message known to the thread only as history quoted inside another is named
     * by the same sender and timestamp and is no message of its own here, and such history may name the
     * sender either way.
     *
     * @param address the message address the locator writes
     * @param quote   the quote, collapsed as the text is
     * @param written the locator as it was written, stripped
     * @param path    the archive path of the source, as the entry writes it
     * @return what is wrong with the locator, absent when it leads to the quote or is not assessed
     */
    public Optional<Worded> fault(MailAddress address, String quote, String written, String path) {
        Set<MailMessage> named = this.messages.stream().filter(address::names).collect(Collectors.toUnmodifiableSet());
        if (named.isEmpty()) {
            return Optional.of(address.sender())
                .filter(sender -> !sender.mentioned(this.text))
                .map(_ -> Worded.of(SourceMailMessage.MESSAGE_NONE, written, path, this.listing()));
        }
        return Optional.of(quote)
            .filter(wanted -> !wanted.isEmpty())
            .filter(wanted -> this.carrying(wanted).noneMatch(named::contains))
            .map(wanted -> this.carrying(wanted).limit(SHOWN).map(MailMessage::described).toList())
            .map(places -> misplaced(places, written, path));
    }

    private static Worded misplaced(List<Worded> places, String written, String path) {
        if (places.isEmpty()) {
            return Worded.of(SourceMailMessage.MESSAGE_SCATTERED, written, path);
        }
        SourceMailMessage where = places.size() == 1 ? SourceMailMessage.MESSAGE_ELSEWHERE
            : SourceMailMessage.MESSAGES_ELSEWHERE;
        return Worded.of(where, written, path, Worded.listed(places));
    }

    private Worded listing() {
        List<Worded> shown = this.messages.stream().limit(LISTED).map(MailMessage::described).toList();
        int rest = this.messages.size() - shown.size();
        return rest == 0 ? Worded.listed(shown)
            : Worded.of(SourceMailMessage.MORE, (Worded) language -> joined(shown, language), rest);
    }

    private static String joined(List<Worded> shown, Language language) {
        return String.join(", ", shown.stream().map(place -> place.in(language)).toList());
    }

    /*
     * The messages whose own text carries an occurrence of the quote whole, each once, in the order
     * the occurrences are found. Each occurrence is placed by a search over where the own texts
     * start, so the work grows with the occurrences and not with the messages times the text.
     */
    private Stream<MailMessage> carrying(String quote) {
        return Stream.iterate(
            this.text.indexOf(quote), start -> start >= 0, start -> this.text.indexOf(quote, start + 1)
        ).map(start -> this.owner(start, start + quote.length()))
            .flatMap(found -> found.stream().mapToObj(this.spoken::get))
            .distinct();
    }

    /*
     * The message whose own text holds a stretch of the text: the last one starting at or before
     * it, when the stretch ends before that message's text does.
     */
    private OptionalInt owner(int start, int end) {
        int low = 0;
        int high = this.spoken.size() - 1;
        while (low < high) {
            int middle = (low + high + 1) >>> 1;
            if (this.spoken.get(middle).start() <= start) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        return IntStream.of(low)
            .filter(found -> found < this.spoken.size())
            .filter(found -> this.holds(found, start, end))
            .findFirst();
    }

    private boolean holds(int found, int start, int end) {
        MailMessage message = this.spoken.get(found);
        return message.start() <= start && end <= message.end();
    }
}
