package eu.ciechanowiec.adocent.rule.source.mail;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * One sender of mail: an address, and the display name written before it when there is one.
 *
 * <p>Two addresses are the same address when their domains are the same without regard to letter
 * case and the parts before the at sign are the same exactly, because a domain is looked up without
 * regard to case while the part before it is the receiving host's to interpret. A display name is
 * compared exactly, since it is the wording the message shows.
 *
 * @param name    the display name, decoded and with its whitespace collapsed, empty when none is written
 * @param address the address
 */
public record Mailbox(String name, String address) {

    private static final String ADDRESS = "[^\\s<>@\",]+@[^\\s<>@\",]+";

    private static final Pattern HEADER = Pattern.compile(
        "\\s*(?:(?<name>[^<>]*?)\\s*<\\s*(?<angle>" + ADDRESS + ")\\s*>|(?<bare>" + ADDRESS + "))\\s*", Pattern.DOTALL
    );

    private static final Pattern WRITTEN = Pattern.compile(
        "(?:(?<name>.*\\S) <(?<angle>" + ADDRESS + ")>|(?<bare>" + ADDRESS + "))", Pattern.DOTALL
    );

    private static final Pattern TOKEN = Pattern.compile(
        "\"(?:[^\"\\\\]|\\\\.)*+\"|\\((?:[^()\\\\]|\\\\.)*+\\)|[^\"(,:;]++|.", Pattern.DOTALL
    );

    private static final Pattern QUOTED = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*+)\"|\\\\(.)", Pattern.DOTALL);

    private static final Pattern RUN = Pattern.compile("\\s+");

    private static final Pattern ENCLOSED = Pattern.compile("\"(.*)\"", Pattern.DOTALL);

    private static final char AT = '@';

    private static final String COMMENT = "(";

    private static final String SPACE = " ";

    private static final String NOTHING = "";

    /**
     * Reads the one sender a {@code From} header names.
     *
     * <p>A comment is dropped, a quoted display name is unquoted, and an encoded word in the display
     * name is decoded. A header naming a group, several senders or a nested comment, or naming no
     * address a sender has, names no sender this reading can compare.
     *
     * @param written the value of the header, one byte to a character
     * @return the sender, absent when the header names no one sender
     */
    public static Optional<Mailbox> header(String written) {
        boolean broken = TOKEN.matcher(written).results().map(Mailbox::structural).anyMatch(Optional::isEmpty);
        return Optional.of(written)
            .filter(_ -> !broken)
            .map(
                header -> TOKEN.matcher(header)
                    .results()
                    .map(Mailbox::structural)
                    .flatMap(Optional::stream)
                    .collect(Collectors.joining())
            ).map(HEADER::matcher)
            .filter(Matcher::matches)
            .map(
                match -> new Mailbox(
                    collapsed(new EncodedWords(unquoted(named(match))).decoded()),
                    new String(addressed(match).getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8)
                )
            );
    }

    /**
     * Reads the sender a locator writes, as {@code address} or {@code Display Name <address>}.
     *
     * <p>A display name written between double quotation marks is read without them.
     *
     * @param written the sender part of the locator
     * @return the sender, absent when the wording is neither form
     */
    public static Optional<Mailbox> written(String written) {
        return Stream.of(WRITTEN.matcher(written))
            .filter(Matcher::matches)
            .map(found -> new Mailbox(collapsed(enclosed(named(found))), addressed(found)))
            .findFirst();
    }

    /**
     * Says whether this sender, as a locator writes it, is the sender of a message.
     *
     * @param sent the sender the message names
     * @return whether the addresses are the same and a display name written here is the message's
     */
    boolean covers(Mailbox sent) {
        boolean named = this.name().isEmpty() || this.name().equals(sent.name());
        return this.sameAddress(sent) && named;
    }

    /**
     * Says whether this sender, as a source entry records it, agrees with the sender of a message.
     *
     * <p>The display name is compared only when both write one, so an entry is held only to the name
     * a message shows and a message is held only to the name an entry records.
     *
     * @param sent the sender the message names
     * @return whether the addresses are the same and the display names are, when both are written
     */
    public boolean agrees(Mailbox sent) {
        boolean unnamed = sent.name().isEmpty() && this.sameAddress(sent);
        return unnamed || this.covers(sent);
    }

    /**
     * Says whether a text mentions this sender anywhere, by address or by display name.
     *
     * <p>The address counts in any letter case, since a mention is not an address that is looked up,
     * and the display name counts as written, since history quoted in a reply may name the sender by
     * the name alone.
     *
     * @param text the text to search
     * @return whether the address occurs in any case, or the display name written here occurs
     */
    boolean mentioned(String text) {
        boolean addressed = Pattern.compile(
            Pattern.quote(this.address()), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
        ).matcher(text)
            .find();
        boolean named = !this.name().isEmpty() && text.contains(this.name());
        return addressed || named;
    }

    /**
     * Names the sender the way mail writes one.
     *
     * @return {@code Display Name <address>}, or the address alone when there is no display name
     */
    public String described() {
        return this.name().isEmpty() ? this.address() : "%s <%s>".formatted(this.name(), this.address());
    }

    private boolean sameAddress(Mailbox sent) {
        int at = this.address().lastIndexOf(AT);
        int other = sent.address().lastIndexOf(AT);
        boolean local = this.address().substring(0, at).equals(sent.address().substring(0, other));
        return local && this.address().substring(at + 1).equalsIgnoreCase(sent.address().substring(other + 1));
    }

    /*
     * A comment reads as a space, and a quotation mark or bracket that opens nothing whole, or a
     * separator of a list or a group outside quotation marks, makes the header unreadable as one
     * sender.
     */
    private static Optional<String> structural(MatchResult token) {
        String text = token.group();
        if (text.startsWith(COMMENT) && text.length() > 1) {
            return Optional.of(SPACE);
        }
        return Optional.of(text).filter(kept -> kept.length() > 1 || "\"(,:;".indexOf(kept.charAt(0)) < 0);
    }

    private static String unquoted(String name) {
        return QUOTED.matcher(name).replaceAll(piece -> Matcher.quoteReplacement(unescaped(piece)));
    }

    private static String unescaped(MatchResult piece) {
        return Optional.ofNullable(piece.group(1))
            .map(inner -> QUOTED.matcher(inner).replaceAll("$2"))
            .orElseGet(() -> piece.group(2));
    }

    private static String enclosed(String name) {
        Matcher quoted = ENCLOSED.matcher(name);
        return quoted.matches() ? quoted.group(1) : name;
    }

    private static String named(MatchResult match) {
        return Optional.ofNullable(match.group("name")).orElse(NOTHING);
    }

    private static String addressed(MatchResult match) {
        return Optional.ofNullable(match.group("angle")).orElseGet(() -> match.group("bare"));
    }

    private static String collapsed(String name) {
        return RUN.matcher(name).replaceAll(SPACE).strip();
    }
}
