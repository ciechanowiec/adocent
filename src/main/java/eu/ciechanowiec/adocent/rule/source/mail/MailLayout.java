package eu.ciechanowiec.adocent.rule.source.mail;

import eu.ciechanowiec.adocent.rule.source.markup.MarkupText;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

/**
 * The messages of one archived file laid out as the text the quote check searches.
 *
 * <p>Each message is laid out whole before the messages it encloses: the fields that address it, then
 * the text of its own parts in order, then each message it encloses in turn, laid out the same way.
 * So the own text of every message is one stretch. A part the message writes as text is read, a part
 * written as markup is read for the text it shows, and a part of any other kind but an enclosed
 * message is an attachment rather than the message, and is passed over. A part of a digest that
 * declares no type is a message, as a digest declares its parts to be by default.
 *
 * <p>Parts and messages are walked from a stack of what is still to be read rather than by calling
 * the reading once per level, so the depth of the nesting costs no depth of calls, and every part is
 * charged to the budget before it is read.
 */
public final class MailLayout {

    private static final List<String> ADDRESSING = List.of("Subject", "From", "To", "Date");

    private static final Pattern RUN = Pattern.compile("\\s+");

    private static final String PLAIN = "text/plain";

    private static final String TEXT = "text/";

    private static final String MARKUP = "text/html";

    private static final String MULTIPART = "multipart/";

    private static final String DIGEST = "multipart/digest";

    private static final String MESSAGE = "message/rfc822";

    private static final String SPACE = " ";

    private final MailBudget budget;

    private final List<String> pieces;

    private final AtomicInteger length;

    private final List<MailMessage> messages;

    /**
     * Opens an empty layout for one file.
     *
     * @param budget what the file may be read into
     */
    public MailLayout(MailBudget budget) {
        this.budget = budget;
        this.pieces = new ArrayList<>();
        this.length = new AtomicInteger();
        this.messages = new ArrayList<>();
    }

    /**
     * Lays out the message a file holds and every message it encloses.
     *
     * @param message the message the file holds
     * @return the text of the thread with the places of its messages
     * @throws IOException when the file asks for more than a message is read into
     */
    public MailMessages read(MailPart message) throws IOException {
        Deque<Node> pending = new ArrayDeque<>();
        pending.push(new Node(message, 0, PLAIN));
        while (!pending.isEmpty()) {
            this.message(pending.pop()).reversed().forEach(pending::push);
        }
        return new MailMessages(String.join(SPACE, this.pieces), this.messages);
    }

    /*
     * The own text of one message, and the messages it encloses, in order, for the caller to lay out
     * after it.
     */
    private List<Node> message(Node message) throws IOException {
        int before = this.length.get();
        this.addressed(message.part());
        List<Node> enclosed = this.walked(message);
        int start = before == 0 ? 0 : before + 1;
        this.messages.add(
            new MailMessage(
                message.part().header("From").flatMap(Mailbox::header),
                message.part().header("Date").flatMap(SentMoment::header),
                message.part().header("Subject").map(value -> new EncodedWords(value).decoded()),
                Math.min(start, this.length.get()), this.length.get()
            )
        );
        return enclosed;
    }

    private void addressed(MailPart message) throws IOException {
        List<String> values = ADDRESSING.stream()
            .map(message::header)
            .flatMap(Optional::stream)
            .map(value -> new EncodedWords(value).decoded())
            .toList();
        for (String value : values) {
            this.add(value);
        }
    }

    private List<Node> walked(Node message) throws IOException {
        Deque<Node> parts = new ArrayDeque<>();
        parts.push(message);
        List<Node> enclosed = new ArrayList<>();
        while (!parts.isEmpty()) {
            this.part(parts.pop(), parts, enclosed);
        }
        return enclosed;
    }

    /*
     * A part holding parts hands them on to be read in their order, a part carrying a message hands
     * that message on to be laid out after this one, and a part written as text is read.
     */
    private void part(Node node, Deque<Node> parts, List<Node> enclosed) throws IOException {
        String type = node.part().type(node.implied());
        Optional<String> boundary = node.part().boundary().filter(_ -> type.startsWith(MULTIPART));
        if (boundary.isPresent()) {
            this.held(node, type, boundary.orElseThrow(), parts);
        } else if (MESSAGE.equals(type)) {
            this.budget.part(node.depth() + 1);
            enclosed.add(new Node(node.part().enclosed(this.budget), node.depth() + 1, PLAIN));
        } else {
            this.spoken(node.part(), type);
        }
    }

    /*
     * The parts a part holds are read in their order, and a part of a digest declaring no type is a
     * message.
     */
    private void held(Node node, String type, String boundary, Deque<Node> parts) throws IOException {
        int depth = node.depth() + 1;
        String implied = DIGEST.equals(type) ? MESSAGE : PLAIN;
        node.part()
            .parts(boundary, this.budget, depth)
            .reversed()
            .forEach(inner -> parts.push(new Node(inner, depth, implied)));
    }

    private void spoken(MailPart part, String type) throws IOException {
        if (type.startsWith(TEXT)) {
            String read = part.text();
            this.add(type.startsWith(MARKUP) ? new MarkupText(read).visible() : read);
        }
    }

    /*
     * A piece is collapsed as the whole-file search collapses text before it is charged and kept, and
     * one space separates it from the piece before it.
     */
    private void add(CharSequence piece) throws IOException {
        String collapsed = RUN.matcher(piece).replaceAll(SPACE).strip();
        this.budget.text(collapsed);
        if (!collapsed.isEmpty()) {
            this.length.addAndGet(collapsed.length() + (this.pieces.isEmpty() ? 0 : 1));
            this.pieces.add(collapsed);
        }
    }

    /*
     * A part waiting to be read, how deep it stands, and the type it has when it declares none.
     */
    private record Node(MailPart part, int depth, String implied) {
    }
}
