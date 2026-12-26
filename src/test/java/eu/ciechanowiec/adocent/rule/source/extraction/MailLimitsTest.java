package eu.ciechanowiec.adocent.rule.source.extraction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.source.mail.MailAddress;
import eu.ciechanowiec.adocent.rule.source.mail.MailBudget;
import eu.ciechanowiec.adocent.rule.source.mail.MailFiles;
import eu.ciechanowiec.adocent.rule.source.mail.MailMessages;
import eu.ciechanowiec.adocent.rule.source.mail.MailText;
import eu.ciechanowiec.adocent.rule.source.mail.Mailbox;
import eu.ciechanowiec.adocent.rule.source.markup.BoundedInput;
import eu.ciechanowiec.adocent.rule.source.markup.CellBudget;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A message built to be far more expensive once read than on disk is read as no text rather than
 * taking the stack or the memory of the run: parts nested past the deepest a message is read to, more
 * parts than a message is read into, a header block past its limit, a file past the largest part and
 * more characters than a workbook is read into. Within the limits the reading grows with the parts
 * rather than with their square.
 */
class MailLimitsTest {

    private static final String HEAD
        = "From: Anna Nowak <anna.nowak@example.com>\r\nDate: Tue, 22 Sep 2026 17:00:00 +0200\r\n";

    private static final String INNERMOST = "The innermost part is reached.";

    private static final String EML = ".eml";

    private static final int DEEPEST = 64;

    private static final String SENT = "1 Sep 2026 09:00 +0000";

    private static final int MEBIBYTE = 1024 * 1024;

    private static final int DELIMITERS = 4 * MEBIBYTE;

    private static final int CHAINED_WORDS = 8 * MEBIBYTE;

    private static final int CHAIN = 8;

    private static final Duration FIVE_SECONDS = Duration.ofSeconds(5);

    private static final String QUOTED_MESSAGE
        = "Content-Type: message/rfc822\r\nContent-Transfer-Encoding: quoted-printable\r\n\r\n";

    @Test
    @SneakyThrows
    void readsPartsNestedAsDeepAsTheLimitAndRefusesOneLevelMore(@TempDir Path root) {
        assertTrue(read(root, nested(DEEPEST)).text().endsWith(INNERMOST));
        IOException refused = assertThrows(IOException.class, () -> read(root, nested(DEEPEST + 1)));
        assertEquals("The message nests its parts more than 64 levels deep", refused.getMessage());
    }

    /*
     * The installed baseline stopped the whole run with a StackOverflowError at 5000 levels. The file
     * is now read as no text, which the rules report as a source to be verified by eye.
     */
    @ParameterizedTest
    @ValueSource(ints = {65, 5000})
    void readsAFileNestedPastTheLimitAsNoTextWithoutAnError(int levels, @TempDir Path root) {
        ReadText read = new ExtractedText(
            archived(root, nested(levels)), new RecognitionCache(new ProjectRepository(root))
        ).read();
        assertEquals(Optional.empty(), read.text());
        assertEquals(Optional.empty(), read.messages());
    }

    @Test
    @SneakyThrows
    void readsMessagesEnclosedAsDeepAsTheLimitAndRefusesOneLevelMore(@TempDir Path root) {
        assertEquals(DEEPEST + 1, read(root, enclosing(DEEPEST)).messages().size());
        assertThrows(IOException.class, () -> read(root, enclosing(DEEPEST + 1)));
    }

    @Test
    @SneakyThrows
    void readsAsManyPartsAsTheLimitAndRefusesOneMore(@TempDir Path root) {
        assertTrue(read(root, parted(MailBudget.PARTS - 1)).text().endsWith("Part 9998."));
        IOException refused = assertThrows(IOException.class, () -> read(root, parted(MailBudget.PARTS)));
        assertEquals("The message holds more than 10000 parts", refused.getMessage());
    }

    @Test
    @SneakyThrows
    void readsAHeaderBlockAsLongAsTheLimitAndRefusesALongerOne(@TempDir Path root) {
        String subject = "Subject: ";
        String filler = "x".repeat(MailBudget.HEAD - subject.length());
        assertEquals(
            filler.length() + 1 + INNERMOST.length(), read(root, subject + filler + "\n\n" + INNERMOST).text().length()
        );
        IOException refused = assertThrows(
            IOException.class, () -> read(root, subject + filler + "y\n\n" + INNERMOST)
        );
        assertEquals("The message holds a header block of more than 1048576 characters", refused.getMessage());
        assertThrows(IOException.class, () -> read(root, subject + filler + "y" + "z".repeat(MailBudget.HEAD)));
    }

    @Test
    @SneakyThrows
    void refusesAFileLargerThanTheLargestPartBeforeReadingIt(@TempDir Path root) {
        Path file = root.resolve("large.eml");
        try (RandomAccessFile sparse = new RandomAccessFile(file.toFile(), "rw")) {
            sparse.setLength(BoundedInput.LARGEST + 1);
        }
        IOException refused = assertThrows(IOException.class, () -> new MailText(file).read());
        assertEquals("The message is larger than 268435456 bytes", refused.getMessage());
    }

    @Test
    void refusesMoreCharactersOfTextThanAWorkbookIsReadInto(@TempDir Path root) {
        String body = "w".repeat((int) CellBudget.CHARACTERS + 1);
        IOException refused = assertThrows(IOException.class, () -> read(root, HEAD + "\r\n" + body));
        assertEquals("The message holds more than 32000000 characters of text", refused.getMessage());
    }

    /*
     * The most messages a file is read into are read, and every one of them named or listed, well
     * within five seconds, and so is text nested as deep as the limit.
     */
    @Test
    void readsTheMostMessagesAndTheDeepestNestingWithinFiveSeconds(@TempDir Path root) {
        String digest = MailFiles.digest(
            IntStream.range(0, (int) (MailBudget.PARTS / 2 - 1))
                .mapToObj(index -> MailFiles.message(MailFiles.PIOTR, SENT, MailFiles.plain("Item " + index + ".")))
                .toList()
        );
        String nobody = "nobody@example.com, 1 September 2026 09:00 UTC";
        String piotr = "piotr@example.com, 1 September 2026 09:00 UTC";
        MailMessages read = assertTimeout(
            FIVE_SECONDS, () -> read(root, MailFiles.message(MailFiles.ANNA, "1 Sep 2026 08:00 +0000", digest))
        );
        assertEquals(MailBudget.PARTS / 2, read.messages().size());
        assertTrue(
            assertTimeout(
                FIVE_SECONDS, () -> read.fault(MailAddress.read(nobody).orElseThrow(), "Item 4998.", nobody, "p")
            ).orElseThrow().in(Language.ENGLISH)
                .endsWith("and 4995 more")
        );
        assertTrue(
            assertTimeout(
                FIVE_SECONDS, () -> read.fault(MailAddress.read(piotr).orElseThrow(), "Item 4998.", piotr, "p")
            ).isEmpty()
        );
        String deep = nested(DEEPEST).replace(INNERMOST, "word ".repeat(MEBIBYTE / "word ".length()) + INNERMOST);
        assertTrue(assertTimeout(FIVE_SECONDS, () -> read(root, deep)).text().endsWith(INNERMOST));
    }

    /*
     * The installed baseline materialized every delimiter line before counting parts, so a body of
     * bare delimiters, four bytes each, ran out of memory. A delimiter is now charged as it is found.
     */
    @Test
    void refusesABodyOfBareDelimitersAsItReadsThemRatherThanAfter(@TempDir Path root) {
        String bare = HEAD + "Content-Type: multipart/mixed; boundary=b\n\n" + "--b\n".repeat(DELIMITERS);
        IOException refused = assertThrows(
            IOException.class, () -> assertTimeout(FIVE_SECONDS, () -> read(root, bare))
        );
        assertEquals("The message holds more than 10000 parts", refused.getMessage());
    }

    /*
     * A From header of one mebibyte made of empty quoted strings or empty comments is read in time
     * linear in its length.
     */
    @ParameterizedTest
    @ValueSource(strings = {"\"\"", "()"})
    void readsTheLongestFromHeaderInLinearTime(String piece) {
        String header = piece.repeat((MailBudget.HEAD - "From: <a@x.com>".length()) / piece.length()) + " <a@x.com>";
        assertEquals(
            Optional.of(new Mailbox("", "a@x.com")), assertTimeout(FIVE_SECONDS, () -> Mailbox.header(header))
        );
    }

    /*
     * A message enclosed in the quoted-printable form inside another is decoded again at every level,
     * so what the decoding of one file reads together is limited to the largest part.
     */
    @Test
    void refusesMoreDecodingOfEnclosedMessagesThanTheLargestPart(@TempDir Path root) {
        String text = HEAD + "\r\n" + "word ".repeat(CHAINED_WORDS);
        String chain = Stream.iterate(text, inner -> HEAD + QUOTED_MESSAGE + inner).skip(CHAIN).findFirst()
            .orElseThrow();
        IOException refused = assertThrows(
            IOException.class, () -> assertTimeout(FIVE_SECONDS, () -> read(root, chain))
        );
        assertEquals("The message encloses more than 268435456 bytes of encoded messages", refused.getMessage());
        assertEquals(2, read(root, HEAD + QUOTED_MESSAGE + HEAD + "\r\n" + INNERMOST).messages().size());
    }

    private static String nested(int levels) {
        String open = IntStream.range(0, levels)
            .mapToObj(
                level -> "Content-Type: multipart/mixed; boundary=\"b%d\"\r%n\r%n--b%d\r%n".formatted(level, level)
            ).collect(Collectors.joining());
        String close = IntStream.range(0, levels)
            .map(level -> levels - 1 - level)
            .mapToObj("\r\n--b%d--\r\n"::formatted)
            .collect(Collectors.joining());
        return HEAD + open + "Content-Type: text/plain\r\n\r\n" + INNERMOST + close;
    }

    private static String enclosing(int levels) {
        return Stream.iterate(
            HEAD + "\r\n" + INNERMOST, inner -> HEAD + "Content-Type: message/rfc822\r\n\r\n" + inner
        ).skip(levels)
            .findFirst()
            .orElseThrow();
    }

    private static String parted(long parts) {
        String body = IntStream.range(0, Math.toIntExact(parts))
            .mapToObj("--p\r\nContent-Type: text/plain\r\n\r\nPart %d.\r\n"::formatted)
            .collect(Collectors.joining());
        return HEAD + "Content-Type: multipart/mixed; boundary=\"p\"\r\n\r\n" + body + "--p--\r\n";
    }

    @SneakyThrows
    private static MailMessages read(Path root, String message) {
        return new MailText(archived(root, message)).read();
    }

    @SneakyThrows
    private static Path archived(Path root, String message) {
        Path file = Files.createTempFile(root, "message", EML);
        Files.writeString(file, message, StandardCharsets.ISO_8859_1);
        return file;
    }
}
