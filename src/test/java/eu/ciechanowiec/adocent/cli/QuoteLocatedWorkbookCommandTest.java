package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.message.SourceLocatorMessage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * The default command rejects a sheet locator that names cells not carrying a quote the archived
 * workbook carries elsewhere, reports it at the locator in the included file that wrote it, and
 * returns to the clean verdict once the locator is repaired or the workbook is restored.
 */
class QuoteLocatedWorkbookCommandTest {

    private static final String ARCHIVE = ".adocent/resources/sources/record.txt";

    private static final String WORKBOOK = ".adocent/resources/sources/gates.xlsx";

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String ITEM = "<<record>>, line 1: \"+The gate is open.+\"";

    private static final String NUMBER = "<<record>>, sheet Gates, cell C2: \"+59.8+\"";

    private static final String MAIN = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";

    private static final String RELATIONSHIPS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";

    private static final String OPEN = "<row r=\"1\"><c r=\"A1\" t=\"inlineStr\"><is><t>Gate</t></is></c>"
        + "<c r=\"B1\" t=\"inlineStr\"><is><t>State</t></is></c></row>"
        + "<row r=\"2\"><c r=\"A2\" t=\"inlineStr\"><is><t>North</t></is></c>"
        + "<c r=\"B2\" t=\"inlineStr\"><is><t>The gate is open.</t></is></c><c r=\"C2\"><v>59.8</v></c></row>";

    /*
     * The same workbook with the sentence moved one row down, as a later copy of the source would
     * hold it.
     */
    private static final String MOVED = OPEN.replace("<row r=\"2\">", "<row r=\"3\">")
        .replace("\"A2\"", "\"A3\"")
        .replace("\"B2\"", "\"B3\"")
        .replace("\"C2\"", "\"C3\"");

    private static final Map<String, String> WRONG = Map.of(
        "sheet Gates, row 1", "sheet Gates, row 2",
        "arkusz Gates, wiersz 3", "sheet Gates, row 2",
        "sheet Gates, cell A2", "sheet Gates, cell B2",
        "arkusz Gates, komórka C2", "sheet Gates, cell B2"
    );

    private static final List<String> RIGHT = List.of(
        "sheet Gates, row 2", "arkusz Gates, wiersz 2", "sheet gates, cell B2", "arkusz Gates, wiersze 1-3",
        "Gates!B1", "row 1"
    );

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void rejectsTheWrongCellsAndAcceptsTheCellsTheQuoteStandsIn(String language, @TempDir Path root) {
        CommandRun run = ArchiveIdentityCommandTest.prepared(root, language);
        Path included = root.resolve(INCLUDED);
        String original = Files.readString(included);
        String control = lint(run, language).output();
        assertEquals(0, LintCommandTest.findings(control).size(), control);
        byte[] bytes = workbook(OPEN);
        Files.write(root.resolve(WORKBOOK), bytes);
        String sheeted = original.replace(ARCHIVE, WORKBOOK).replace(recorded(original), digest(bytes));
        committed(root, included, sheeted);
        WRONG.forEach(
            (locator, place) -> assertAt(
                located(run, language, sheeted, locator), original, elsewhere(language, locator, place)
            )
        );
        RIGHT.forEach(
            locator -> assertEquals(ExitCode.COMPLETED, located(run, language, sheeted, locator).code(), locator)
        );
        String numeric = sheeted.replace(
            new SourceNotation(language).citation(ITEM),
            NUMBER.replace("sheet Gates, cell C2", new SourceNotation(language).locator("sheet Gates, cell C2"))
        );
        Files.writeString(included, numeric);
        assertEquals(ExitCode.COMPLETED, lint(run, language).code());
        Files.writeString(included, numeric.replace("59.8+", "59+"));
        assertEquals(
            new SourceNotation(language).said(
                SourceLocatorMessage.CELLS_SCATTERED, new SourceNotation(language).locator("sheet Gates, cell C2"),
                WORKBOOK
            ),
            single(lint(run, language)).get("message").asString()
        );
        byte[] moved = workbook(MOVED);
        Files.write(root.resolve(WORKBOOK), moved);
        String cited = sheeted.replace(
            new SourceNotation(language).citation(ITEM), new SourceNotation(language).item(ITEM, "sheet Gates, row 2")
        );
        committed(root, included, cited.replace(digest(bytes), digest(moved)));
        assertAt(lint(run, language), original, elsewhere(language, "sheet Gates, row 2", "sheet Gates, row 3"));
        Files.write(root.resolve(WORKBOOK), bytes);
        committed(root, included, cited);
        assertEquals(ExitCode.COMPLETED, lint(run, language).code());
        committed(root, included, original);
        assertEquals(control, lint(run, language).output());
    }

    @SneakyThrows
    private static Outcome located(CommandRun run, String language, String sheeted, String locator) {
        Files.writeString(
            run.workingDirectory().resolve(INCLUDED), sheeted.replace(
                new SourceNotation(language).citation(ITEM), new SourceNotation(language).item(ITEM, locator)
            )
        );
        return lint(run, language);
    }

    private static String elsewhere(String language, String locator, String place) {
        SourceNotation notation = new SourceNotation(language);
        return notation.said(
            SourceLocatorMessage.CELLS_ELSEWHERE, notation.locator(locator), WORKBOOK, notation.locator(place)
        );
    }

    private static void assertAt(Outcome outcome, String original, String expected) {
        assertEquals(
            expected,
            QuoteLocatedCommandTest.locatedAt(outcome, original).get("message").asString()
        );
    }

    private static JsonNode single(Outcome outcome) {
        return QuoteLocatedCommandTest.single(outcome);
    }

    private static Outcome lint(CommandRun run, String language) {
        return QuoteLocatedCommandTest.lint(run, language);
    }

    private static void committed(Path root, Path included, String text) {
        QuoteLocatedCommandTest.committed(root, included, text);
    }

    /*
     * A minimal workbook of the office format with one worksheet named Gates.
     */
    @SneakyThrows
    private static byte[] workbook(String rows) {
        Map<String, String> parts = Map.of(
            "xl/workbook.xml",
            "<workbook xmlns=\"%s\" xmlns:r=\"%s\"><sheets><sheet name=\"Gates\" sheetId=\"1\" r:id=\"rId1\"/>"
                .formatted(MAIN, RELATIONSHIPS) + "</sheets></workbook>",
            "xl/_rels/workbook.xml.rels",
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"%s/worksheet\" Target=\"worksheets/sheet1.xml\"/>"
                    .formatted(RELATIONSHIPS)
                + "</Relationships>",
            "xl/worksheets/sheet1.xml",
            "<worksheet xmlns=\"%s\"><sheetData>%s</sheetData></worksheet>".formatted(MAIN, rows)
        );
        ByteArrayOutputStream written = new ByteArrayOutputStream();
        try (ZipOutputStream container = new ZipOutputStream(written)) {
            for (String name : parts.keySet().stream().sorted().toList()) {
                stored(container, name, parts.getOrDefault(name, ""));
            }
        }
        return written.toByteArray();
    }

    @SneakyThrows
    private static void stored(ZipOutputStream container, String name, String text) {
        container.putNextEntry(new ZipEntry(name));
        container.write(text.getBytes(StandardCharsets.UTF_8));
        container.closeEntry();
    }

    /*
     * The digest the entry records for the text archive it starts with.
     */
    private static String recorded(String entry) {
        String recorded = entry.lines().filter(line -> line.startsWith("SHA-256::")).findFirst().orElseThrow();
        return recorded.substring(recorded.indexOf("`+") + 2, recorded.indexOf("+`"));
    }

    @SneakyThrows
    private static String digest(byte[] bytes) {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
}
