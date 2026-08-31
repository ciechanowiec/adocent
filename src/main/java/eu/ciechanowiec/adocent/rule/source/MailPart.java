package eu.ciechanowiec.adocent.rule.source;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * One stored message, or one part of one, read for what it says.
 *
 * <p>A message is header lines, a blank line, and a body, and a part of a message is written the
 * same way, so the two are one thing here and a message carrying parts is read by reading each of
 * its parts. The text of the message is what a reader of it saw: the fields that address it, the
 * bodies written as text, and the text shown by the bodies written as markup. A body written as
 * anything else is an attachment rather than the message, and is passed over.
 *
 * <p>The message is held one byte to a character, because the bytes are what the transfer encodings
 * are written over: a body is decoded out of its encoding first, and only the bytes that come out of
 * that are read in the character set the part declares.
 *
 * @param written the message or part, one byte to a character
 */
record MailPart(String written) {

    private static final Pattern FOLDED = Pattern.compile("\\r?\\n[ \\t]+");

    private static final Pattern BLANK = Pattern.compile("\\r?\\n\\r?\\n");

    private static final Pattern SOFT = Pattern.compile("=\\r?\\n");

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

    private static final String TEXT = "text/";

    private static final String MARKUP = "text/html";

    private static final String SPACE = " ";

    private static final String NONE = "";

    private static final String CLOSING = "--";

    private static final int HEXADECIMAL = 16;

    /**
     * Gives one header of the message, unfolded and read as text.
     *
     * @param name the name of the header, in any case
     * @return the value of the first header of that name, when the message writes one
     */
    Optional<String> header(String name) {
        String opening = name.toLowerCase(Locale.ROOT) + ":";
        return this.head()
            .lines()
            .filter(line -> line.toLowerCase(Locale.ROOT).startsWith(opening))
            .map(line -> line.substring(opening.length()).strip())
            .map(value -> new String(value.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8))
            .findFirst();
    }

    /**
     * Reads the text a reader of this message or part saw.
     *
     * @return that text, or nothing when the part carries something other than text
     */
    String visible() {
        Optional<String> delimiter = this.delimiter();
        return delimiter.isEmpty()
            ? this.carried()
            : delimiter.stream()
                .flatMap(boundary -> this.parts(boundary).stream())
                .map(MailPart::visible)
                .collect(Collectors.joining(SPACE));
    }

    /*
     * A part that holds no other parts is the text of its own kind, and a kind that is not text at
     * all is nothing a reader of the message saw.
     */
    private String carried() {
        if (this.type().startsWith(MARKUP)) {
            return new MarkupText(this.content()).visible();
        }
        return this.type().startsWith(TEXT) ? this.content() : NONE;
    }

    private List<MailPart> parts(String boundary) {
        return Stream.of(this.body().split(Pattern.quote(CLOSING + boundary)))
            .skip(1)
            .filter(chunk -> !chunk.stripLeading().startsWith(CLOSING))
            .map(chunk -> new MailPart(chunk.stripLeading()))
            .toList();
    }

    private String head() {
        Matcher blank = BLANK.matcher(this.written());
        String block = blank.find() ? this.written().substring(0, blank.start()) : this.written();
        return FOLDED.matcher(block).replaceAll(SPACE);
    }

    private String body() {
        Matcher blank = BLANK.matcher(this.written());
        return blank.find() ? this.written().substring(blank.end()) : NONE;
    }

    private String type() {
        return this.contentType().toLowerCase(Locale.ROOT);
    }

    private Optional<String> delimiter() {
        return found(DELIMITER, this.contentType());
    }

    private String content() {
        return new String(this.raw(), this.charset());
    }

    private Charset charset() {
        return found(CHARSET, this.contentType())
            .filter(Charset::isSupported)
            .map(Charset::forName)
            .orElse(StandardCharsets.UTF_8);
    }

    private String contentType() {
        return this.header(TYPE).orElse(TEXT);
    }

    private byte[] raw() {
        String body = this.body();
        return switch (this.header(ENCODING).orElse(NONE).strip().toLowerCase(Locale.ROOT)) {
            case BASE64 -> based(body);
            case QUOTED -> escaped(body);
            default -> body.getBytes(StandardCharsets.ISO_8859_1);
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
     * body are dropped, and every other byte is written as its two hexadecimal digits.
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
