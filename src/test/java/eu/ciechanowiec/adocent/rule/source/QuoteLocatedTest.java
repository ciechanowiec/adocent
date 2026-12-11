package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.SourceLocatorMessage;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.entry.SourceWorkspace;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A line locator of a quote found in an archived text file must name lines carrying the whole quote,
 * and every other locator, format and outcome is left to the rules that already own it.
 */
@ParameterizedClass
@EnumSource(Language.class)
class QuoteLocatedTest {

    private static final char BYTE_ORDER_MARK = 0xFEFF;

    private static final String CODE = "import json\nfrom shop import Client\n\ndef store(order):\n    return order\n";

    private static final String DEFINITION = "def store(order):";

    private static final String BOTH = "def store(order): return order";

    private static final String PATH = ".adocent/resources/sources/service.py";

    private static final int BLOCK = 512;

    private static final int MODE = 100;

    private static final int OWNER = 108;

    private static final int GROUP = 116;

    private static final int SIZE = 124;

    private static final int TIME = 136;

    private static final int SUM = 148;

    private static final int TYPE = 156;

    private static final int MAGIC = 257;

    private static final int VERSION = 263;

    private static final int MASK = 0xFF;

    private static final int CODE_LINES = 5;

    private static final String OPENING = "The service stores the order.footnote:code[<<code>>, ";

    private final Language language;

    QuoteLocatedTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "line 4", "lines 4-5", "lines 1-5", "wiersz 4", "service.py, line 4", PATH + ", lines 3-4",
            "page 2", "Line 2", "service.py:2", "other.py, line 2", "l. 2"
        }
    )
    void acceptsLinesCarryingTheQuoteAndLeavesOtherLocatorsUnread(String locator, @TempDir Path root) {
        assertEquals(List.of(), findings(root, CODE, locator, DEFINITION));
    }

    @ParameterizedTest
    @ValueSource(strings = {"line 2", "wiersz 2", "lines 1-3", "service.py, line 5", PATH + ", wiersze 1-2"})
    void rejectsLinesThatDoNotCarryAQuoteTheFileCarriesElsewhere(String locator, @TempDir Path root) {
        List<Finding> found = findings(root, CODE, locator, DEFINITION);
        assertEquals(1, found.size());
        assertEquals(
            SourceSaid.said(this.language, SourceLocatorMessage.LINES_ELSEWHERE, locator, PATH, SourceSaid.lines("4")),
            found.getFirst().message()
        );
        assertEquals(3, found.getFirst().span().startLine());
        assertEquals(OPENING.length() + 1, found.getFirst().span().startColumn());
        assertEquals(OPENING.length() + locator.length(), found.getFirst().span().endColumn());
    }

    @Test
    void asksARangeOfAQuoteRunningOntoTheNextLine(@TempDir Path root) {
        assertEquals(List.of(), findings(root, CODE, "lines 4-5", BOTH));
        List<Finding> found = findings(root, CODE, "line 4", BOTH);
        assertEquals(
            List.of(
                SourceSaid.said(
                    this.language, SourceLocatorMessage.LINES_ELSEWHERE, "line 4", PATH, SourceSaid.lines("4-5")
                )
            ),
            found.stream().map(Finding::message).toList()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"line 6", "line 0", "lines 5-4", "wiersze 2-6", "line 99999999999999"})
    void rejectsALocatorNamingLinesTheFileDoesNotHave(String locator, @TempDir Path root) {
        assertEquals(
            List.of(SourceSaid.said(this.language, SourceLocatorMessage.LINES_BEYOND, locator, PATH, CODE_LINES)),
            findings(root, CODE, locator, "import json").stream().map(Finding::message).toList()
        );
    }

    @Test
    void namesTheFirstThreeLinesARepeatedQuoteStandsOn(@TempDir Path root) {
        String repeated = "x = 1\ny = 2\nx = 1\nx = 1\nx = 1\n";
        assertEquals(
            List.of(
                SourceSaid.said(
                    this.language, SourceLocatorMessage.LINES_ELSEWHERE, "line 2", PATH,
                    SourceSaid.listed(SourceSaid.lines("1"), SourceSaid.lines("3"), SourceSaid.lines("4"))
                )
            ),
            findings(root, repeated, "line 2", "x = 1").stream().map(Finding::message).toList()
        );
        assertEquals(List.of(), findings(root, repeated, "line 5", "x = 1"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"\r\n", "\n"})
    void countsLinesOfAFileWithAByteOrderMarkAndNoFinalEnding(String ending, @TempDir Path root) {
        String text = BYTE_ORDER_MARK + CODE.strip().replace("\n", ending);
        assertEquals(List.of(), findings(root, text, "line 5", "return order"));
        assertEquals(List.of(), findings(root, text, "line 1", "import json"));
        assertEquals(1, findings(root, text, "line 4", "return order").size());
        assertEquals(1, findings(root, text, "line 6", "return order").size());
    }

    @Test
    void readsALoneCarriageReturnAsTextOfItsLine(@TempDir Path root) {
        String text = CODE.replace("\n", "\r");
        assertEquals(List.of(), findings(root, text, "line 1", DEFINITION));
        assertEquals(1, findings(root, text, "line 4", DEFINITION).size());
    }

    @Test
    void leavesAQuoteMissingFromTheFileToTheRuleAboutTheQuote(@TempDir Path root) {
        assertEquals(List.of(), findings(root, CODE, "line 2", "def Store(order):"));
    }

    @Test
    @SneakyThrows
    void leavesAFileThatIsNotUtf8Unread(@TempDir Path root) {
        Path archive = root.resolve(PATH);
        Files.createDirectories(archive.getParent());
        Files.writeString(archive, "café = 1\nstore = 2\n", StandardCharsets.ISO_8859_1);
        SourceReading reading = new SourceWorkspace(root, this.language).reading(document(PATH, "line 1", "store = 2"));
        assertEquals(List.of(), located(reading));
    }

    @Test
    @SneakyThrows
    void leavesAFileReadOutOfAContainerUnread(@TempDir Path root) {
        String page = ".adocent/resources/sources/service.html";
        Path archive = root.resolve(page);
        Files.createDirectories(archive.getParent());
        Files.writeString(archive, "<p>first</p>\n<p>second</p>\n");
        SourceReading reading = new SourceWorkspace(root, this.language).reading(document(page, "line 1", "second"));
        assertEquals(List.of(), located(reading));
    }

    @ParameterizedTest
    @ValueSource(strings = {".tar", ".TAR", ".tgz", ".tar.gz", ".tar.bz2", ".tar.xz", ".zip", ".jar", ".7z"})
    void leavesAnArchiveOfSeveralFilesUnreadByItsLines(String suffix, @TempDir Path root) {
        byte[] bytes = tarred();
        assertEquals(1, archived(root, ".adocent/resources/sources/repo.txt", bytes).size());
        assertEquals(List.of(), archived(root, ".adocent/resources/sources/repo" + suffix, bytes));
    }

    @Test
    void measuresEveryItemOfOneFootnoteOnItsOwn(@TempDir Path root) {
        String first = "line 4: \"+" + DEFINITION + "+\"; <<code>>, line 5";
        List<Finding> found = findings(root, CODE, first, "import json");
        assertEquals(1, found.size());
        assertEquals(
            SourceSaid.said(this.language, SourceLocatorMessage.LINES_ELSEWHERE, "line 5", PATH, SourceSaid.lines("1")),
            found.getFirst().message()
        );
        assertEquals(OPENING.length() + first.length() - "line 5".length() + 1, found.getFirst().span().startColumn());
    }

    /*
     * A tape archive of two small files in the portable ustar layout, written here rather than by a
     * tool so that no platform adds headers of its own. It is valid UTF-8 text throughout, because
     * its headers are ASCII padded with zeros. The second line of its second member is not the
     * second line of the archive.
     */
    private static byte[] tarred() {
        ByteArrayOutputStream archive = new ByteArrayOutputStream();
        archive.writeBytes(member("a.txt", "alpha\nbeta\n"));
        archive.writeBytes(member("b.py", "import json\n" + DEFINITION + "\n"));
        archive.writeBytes(new byte[BLOCK * 2]);
        return archive.toByteArray();
    }

    private static byte[] member(String name, String text) {
        byte[] content = text.getBytes(StandardCharsets.US_ASCII);
        byte[] padded = new byte[(content.length + BLOCK - 1) / BLOCK * BLOCK];
        System.arraycopy(content, 0, padded, 0, content.length);
        ByteArrayOutputStream written = new ByteArrayOutputStream();
        written.writeBytes(header(name, content.length));
        written.writeBytes(padded);
        return written.toByteArray();
    }

    private static byte[] header(String name, int length) {
        byte[] header = new byte[BLOCK];
        put(header, 0, name);
        put(header, MODE, "0000644");
        put(header, OWNER, "0000000");
        put(header, GROUP, "0000000");
        put(header, SIZE, "%011o".formatted(length));
        put(header, TIME, "00000000000");
        put(header, SUM, "        ");
        put(header, TYPE, "0");
        put(header, MAGIC, "ustar");
        put(header, VERSION, "00");
        int sum = 0;
        for (byte value : header) {
            sum += value & MASK;
        }
        put(header, SUM, "%06o".formatted(sum));
        return header;
    }

    private static void put(byte[] header, int offset, String field) {
        byte[] bytes = field.getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(bytes, 0, header, offset, bytes.length);
    }

    @SneakyThrows
    private List<Finding> archived(Path root, String path, byte[] bytes) {
        Path archive = root.resolve(path);
        Files.createDirectories(archive.getParent());
        Files.write(archive, bytes);
        return located(new SourceWorkspace(root, this.language).reading(document(path, "line 2", DEFINITION)));
    }

    @SneakyThrows
    private List<Finding> findings(Path root, String text, String locator, String quote) {
        Path archive = root.resolve(PATH);
        Files.createDirectories(archive.getParent());
        Files.writeString(archive, text);
        return located(new SourceWorkspace(root, this.language).reading(document(PATH, locator, quote)));
    }

    private List<Finding> located(SourceReading reading) {
        return new QuoteLocated(new ProjectEvidence(reading.repository())).findings(reading.parsed());
    }

    private static String document(String archived, String locator, String quote) {
        return """
            = Notes

            %s%s: "+%s+".]

            [[sources]]
            == Sources

            . [[code,Service Code]]_Service Code_
            [horizontal.source-fields]
            Title:: Service code
            Type:: Repository
            Host and path:: example.org/shop
            Archived as:: `%s`
            SHA-256:: `+aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa+`
            """.formatted(OPENING, locator, quote, archived);
    }
}
