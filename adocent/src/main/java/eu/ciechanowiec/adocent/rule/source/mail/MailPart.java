package eu.ciechanowiec.adocent.rule.source.mail;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * One stored message, or one part of one, as a stretch of the text it was written in.
 *
 * <p>A message is header lines, a blank line, and a body, and a part of a message is written the
 * same way, so the two are one thing here. A part is kept as the offsets of its body in the text of
 * the file rather than as a copy of it, so the parts nested inside one another share one text and
 * reading them costs no copy per level. A part whose headers are empty opens with the blank line.
 *
 * <p>The text is held one byte to a character, because the bytes are what the transfer encodings
 * are written over: a body is decoded out of its encoding first, and only the bytes that come out of
 * that are read in the character set the part declares.
 *
 * @param head    the headers of the part
 * @param written the text the part is a stretch of, one byte to a character
 * @param body    the offset the body of the part starts at
 * @param end     the offset the part ends at
 */
public record MailPart(MailHead head, String written, int body, int end) {

    private static final Pattern BREAK = Pattern.compile("\\r?\\n");

    private static final Pattern BLANK = Pattern.compile("\\r?\\n\\r?\\n");

    private static final Pattern SOFT = Pattern.compile("=[ \\t]*\\r?\\n");

    private static final Pattern ESCAPED = Pattern.compile("=([0-9a-fA-F]{2})");

    private static final Pattern DELIMITER = Pattern.compile(
        "boundary=\"?([^\";]+)\"?", Pattern.CASE_INSENSITIVE
    );

    private static final Pattern CHARSET = Pattern.compile(
        "charset=\"?([^\";\\s]+)\"?", Pattern.CASE_INSENSITIVE
    );

    private static final String TYPE = "Content-Type";

    private static final String ENCODING = "Content-Transfer-Encoding";

    private static final String BASE64 = "base64";

    private static final String QUOTED = "quoted-printable";

    private static final String NONE = "";

    private static final char LINE_FEED = '\n';

    private static final int HEXADECIMAL = 16;

    private static final int CLOSING = 1;

    private static final int SEPARATOR = 4;

    /**
     * Reads a part standing between two offsets of a text.
     *
     * <p>The headers are looked for no further than the longest header block a message is read to,
     * so a part with no blank line is not searched to its end.
     *
     * @param written the text, one byte to a character
     * @param start   the offset the part starts at
     * @param end     the offset the part ends at
     * @param budget  what the file may still be read into
     * @return the part
     * @throws IOException when the header block is longer than a message is read to
     */
    public static MailPart of(String written, int start, int end, MailBudget budget) throws IOException {
        Matcher opening = BREAK.matcher(written).region(start, end);
        if (opening.lookingAt()) {
            return new MailPart(MailHead.of(NONE), written, opening.end(), end);
        }
        Matcher blank = BLANK.matcher(written).region(start, Math.min(end, start + MailBudget.HEAD + SEPARATOR));
        boolean separated = blank.find();
        int head = separated ? blank.start() : end;
        budget.head(head - start);
        return new MailPart(MailHead.of(written.substring(start, head)), written, separated ? blank.end() : end, end);
    }

    /**
     * Gives one header of the part.
     *
     * @param name the name of the header, in any case
     * @return the value of the first header of that name, one byte to a character
     */
    Optional<String> header(String name) {
        return this.head().value(name);
    }

    /**
     * Gives the media type the part declares, without its parameters and in lowercase.
     *
     * @param implied the type a part declaring none has where it stands
     * @return the declared type, or the implied one
     */
    String type(String implied) {
        return this.header(TYPE)
            .map(declared -> declared.split(";", 2)[0].strip().toLowerCase(Locale.ROOT))
            .filter(declared -> !declared.isEmpty())
            .orElse(implied);
    }

    /**
     * Gives the boundary the part declares between the parts it holds.
     *
     * @return the boundary, with the case it is declared in, absent when the part declares none
     */
    Optional<String> boundary() {
        return this.header(TYPE).flatMap(declared -> found(DELIMITER, declared));
    }

    /**
     * Reads the parts the body holds between the lines that the boundary delimits it with.
     *
     * <p>A delimiter is a line of its own: two hyphens and the boundary, optionally closed by two more
     * hyphens and followed by nothing but spaces or tabs. What stands before the first delimiter and
     * after the closing one is not a part. A body with no closing delimiter ends its last part at its
     * own end. Each part is charged to the budget before it is read.
     *
     * @param boundary the boundary the part declares
     * @param budget   what the file may still be read into
     * @param depth    how many levels the parts stand below the message the file holds
     * @return the parts, in order
     * @throws IOException when the file holds more parts than a message is read into, or one of them
     *                     stands too deep or writes too long a header block
     */
    List<MailPart> parts(String boundary, MailBudget budget, int depth) throws IOException {
        Matcher lines = Pattern.compile(
            "^--" + Pattern.quote(boundary) + "(--)?[ \\t]*\\r?$", Pattern.MULTILINE | Pattern.UNIX_LINES
        ).matcher(this.written())
            .region(this.body(), this.end());
        List<MailPart> parts = new ArrayList<>();
        int open = this.opening(lines);
        while (open < this.end()) {
            int close = this.closing(lines);
            budget.part(depth);
            parts.add(of(this.written(), open, close, budget));
            open = close < this.end() ? this.opened(lines) : this.end();
        }
        return parts;
    }

    /*
     * Where the first part opens: after the first delimiter, or nowhere when there is none.
     */
    private int opening(Matcher lines) {
        return lines.find() ? this.opened(lines) : this.end();
    }

    /*
     * Where the part being read closes: at the next delimiter, or at the end of the body.
     */
    private int closing(Matcher lines) {
        return lines.find() ? lines.start() : this.end();
    }

    /*
     * A part opens on the line after a delimiter, and nothing opens after the closing one.
     */
    private int opened(MatchResult delimiter) {
        return Optional.ofNullable(delimiter.group(CLOSING)).isPresent() ? this.end() : this.after(delimiter.end());
    }

    /**
     * Reads the message the part carries, as a part of type {@code message/rfc822} does.
     *
     * <p>A message carried in no transfer encoding is the body itself. A message carried in base64 or
     * in the quoted-printable form is the bytes that come out of decoding it, and the body is charged to
     * the budget before it is decoded, because a message enclosed in such a form inside another is
     * decoded again at every level.
     *
     * @param budget what the file may still be read into
     * @return the message
     * @throws IOException when the header block of the message is longer than a message is read to, or
     *                     the file has asked for more decoding than a message is read into
     */
    MailPart enclosed(MailBudget budget) throws IOException {
        if (this.encoding().isEmpty()) {
            return of(this.written(), this.body(), this.end(), budget);
        }
        budget.decoded(this.end() - this.body());
        String decoded = new String(this.raw(), StandardCharsets.ISO_8859_1);
        return of(decoded, 0, decoded.length(), budget);
    }

    /**
     * Reads the body as text: decoded out of its transfer encoding and read in its character set.
     *
     * @return the text of the body
     */
    String text() {
        return new String(this.raw(), this.charset());
    }

    private int after(int delimiter) {
        return delimiter < this.end() && this.written().charAt(delimiter) == LINE_FEED ? delimiter + 1 : delimiter;
    }

    private Charset charset() {
        return this.header(TYPE)
            .flatMap(declared -> found(CHARSET, declared))
            .flatMap(name -> new MailCharset(name).charset())
            .orElse(StandardCharsets.UTF_8);
    }

    private String encoding() {
        return Stream.of(BASE64, QUOTED)
            .filter(this.header(ENCODING).orElse(NONE).strip().toLowerCase(Locale.ROOT)::equals)
            .findFirst()
            .orElse(NONE);
    }

    private byte[] raw() {
        String stretch = this.written().substring(this.body(), this.end());
        return switch (this.encoding()) {
            case BASE64 -> based(stretch);
            case QUOTED -> escaped(stretch);
            default -> stretch.getBytes(StandardCharsets.ISO_8859_1);
        };
    }

    private static byte[] based(String body) {
        try {
            return Base64.getMimeDecoder().decode(body);
        } catch (IllegalArgumentException _) {
            return body.getBytes(StandardCharsets.ISO_8859_1);
        }
    }

    /*
     * A body written with the printable characters left alone: the line breaks that only wrap the
     * body are dropped, with any spaces or tabs a transport left before them, and every other byte is
     * written as its two hexadecimal digits.
     */
    private static byte[] escaped(CharSequence body) {
        String joined = SOFT.matcher(body).replaceAll(NONE);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        Matcher escaped = ESCAPED.matcher(joined);
        int read = 0;
        while (escaped.find()) {
            bytes.writeBytes(joined.substring(read, escaped.start()).getBytes(StandardCharsets.ISO_8859_1));
            bytes.write(Integer.parseInt(escaped.group(1), HEXADECIMAL));
            read = escaped.end();
        }
        bytes.writeBytes(joined.substring(read).getBytes(StandardCharsets.ISO_8859_1));
        return bytes.toByteArray();
    }

    private static Optional<String> found(Pattern pattern, CharSequence text) {
        Matcher written = pattern.matcher(text);
        return Stream.of(written).filter(Matcher::find).map(match -> match.group(1)).findFirst();
    }
}
