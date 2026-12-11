package eu.ciechanowiec.adocent.rule.source.mail;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The value of one header, read the way a mail client shows it.
 *
 * <p>A header is written in plain ASCII, and a word outside ASCII is written as an encoded word: the
 * character set, then {@code B} for base64 or {@code Q} for a quoted-printable form, then the encoded
 * bytes, between {@code =?} and {@code ?=}. A client shows the word decoded, and shows two encoded
 * words separated by nothing but whitespace as one run, because the whitespace between them is only
 * where the header was folded. Adjacent words of one character set and encoding are decoded as one
 * sequence of bytes, since a client may split one character across them. A header written in raw
 * eight-bit bytes is read as UTF-8, which is what such a header is written in.
 *
 * <p>A word that cannot be decoded, because it names a character set the runtime does not know or
 * its bytes are not what its encoding says, is shown as written, since that is all a reader of the
 * header has.
 *
 * @param written the value, one byte to a character, as the header writes it
 */
record EncodedWords(String written) {

    private static final Pattern WORD = Pattern.compile(
        "=\\?([^?\\s*]+)(?:\\*[^?\\s]*)?\\?([BbQq])\\?([^?\\s]*)\\?="
    );

    private static final Pattern BETWEEN = Pattern.compile("[ \\t\\r\\n]*");

    private static final Pattern QUOTED = Pattern.compile("=([0-9A-Fa-f]{2})|_|[^=_]+");

    private static final Pattern BROKEN = Pattern.compile("=(?![0-9A-Fa-f]{2})");

    private static final String BASE64 = "b";

    private static final String UNDERSCORE = "_";

    /**
     * Reads the value as a client shows it.
     *
     * @return the value with its eight-bit bytes read as UTF-8 and its encoded words decoded
     */
    String decoded() {
        String read = new String(this.written().getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8);
        Matcher words = WORD.matcher(read);
        StringBuilder shown = new StringBuilder(read.length());
        Run run = new Run();
        int after = 0;
        while (words.find()) {
            shown.append(run.shown(read.substring(after, words.start()), word(words.toMatchResult()), words.group()));
            after = words.end();
        }
        return shown.append(run.flushed()).append(read.substring(after)).toString();
    }

    private static Optional<Word> word(MatchResult word) {
        Optional<Charset> charset = new MailCharset(word.group(1)).charset();
        String encoding = word.group(2).toLowerCase(Locale.ROOT);
        Optional<byte[]> bytes = BASE64.equals(encoding) ? based(word.group(3)) : quoted(word.group(3));
        return charset.flatMap(
            set -> bytes.map(read -> new Word(set, encoding, new String(read, StandardCharsets.ISO_8859_1)))
        );
    }

    private static Optional<byte[]> based(String text) {
        try {
            return Optional.of(Base64.getDecoder().decode(text));
        } catch (IllegalArgumentException _) {
            return Optional.empty();
        }
    }

    /*
     * An underscore stands for a space and an equals sign opens the two hexadecimal digits of a byte,
     * so an equals sign not followed by two such digits makes the word something other than what it
     * says it is.
     */
    private static Optional<byte[]> quoted(CharSequence text) {
        if (BROKEN.matcher(text).find()) {
            return Optional.empty();
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        QUOTED.matcher(text).results().forEach(piece -> written(piece, bytes));
        return Optional.of(bytes.toByteArray());
    }

    private static void written(MatchResult piece, ByteArrayOutputStream bytes) {
        Optional<String> escaped = Optional.ofNullable(piece.group(1));
        if (escaped.isPresent()) {
            bytes.write(HexFormat.fromHexDigits(escaped.orElseThrow()));
        } else if (UNDERSCORE.equals(piece.group())) {
            bytes.write(' ');
        } else {
            bytes.writeBytes(piece.group().getBytes(StandardCharsets.ISO_8859_1));
        }
    }

    /*
     * One decodable word: its character set and encoding, and its bytes, one byte to a character.
     */
    private record Word(Charset charset, String encoding, String bytes) {

        boolean continues(Word before) {
            return this.charset().equals(before.charset()) && this.encoding().equals(before.encoding());
        }
    }

    /*
     * The decoded words not shown yet. Words of one character set and encoding separated by nothing but
     * whitespace are one run of bytes, because a client may split one character across two words, and
     * the run is decoded as one when a word of another kind, or anything else, follows it.
     */
    private static final class Run {

        private final ByteArrayOutputStream bytes;

        private final List<Word> last;

        Run() {
            this.bytes = new ByteArrayOutputStream();
            this.last = new ArrayList<>(1);
        }

        /*
         * What to show before a word, and the word itself when it is not decoded. The whitespace
         * between two decoded words is only where the header was folded, so it is not shown.
         */
        String shown(String gap, Optional<Word> word, String written) {
            boolean adjacent = word.isPresent() && !this.last.isEmpty() && BETWEEN.matcher(gap).matches();
            boolean continued = adjacent && word.orElseThrow().continues(this.last.getFirst());
            String kept = adjacent ? "" : gap;
            String before = continued ? "" : this.flushed() + kept;
            word.ifPresent(this::started);
            return before + word.map(_ -> "").orElse(written);
        }

        String flushed() {
            String text = this.last.isEmpty() ? "" : this.bytes.toString(this.last.getFirst().charset());
            this.bytes.reset();
            this.last.clear();
            return text;
        }

        private void started(Word word) {
            this.last.clear();
            this.last.add(word);
            this.bytes.writeBytes(word.bytes().getBytes(StandardCharsets.ISO_8859_1));
        }
    }
}
