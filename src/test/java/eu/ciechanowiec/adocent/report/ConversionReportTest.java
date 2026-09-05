package eu.ciechanowiec.adocent.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

/*
 * What a person reads after a conversion, which is the one command whose answer is the files it wrote
 * rather than anything it said.
 */
class ConversionReportTest {

    private static final String DOCUMENT = "README.adoc";

    private static final Elapsed TOOK = new Elapsed(Duration.ofSeconds(72));

    private static final Decoration PLAIN = new Decoration(false);

    private static final ProducedFile HTML = new ProducedFile("README.html", OptionalLong.of(842_137));

    private static final ProducedFile PDF = new ProducedFile("README.pdf", OptionalLong.of(1_247_000));

    private static final ProducedFile DOCX = new ProducedFile("README.docx", OptionalLong.empty());

    @Test
    void namesEveryFileTheConversionWroteBesideItsSize() {
        List<String> lines = written(List.of(HTML, PDF));
        assertTrue(lines.getFirst().contains("README.html"), lines.getFirst());
        assertTrue(lines.getFirst().contains("842.1 kB"), lines.getFirst());
        assertTrue(lines.get(1).contains("1.2 MB"), lines.get(1));
    }

    /*
     * A file whose size could not be read is still named. The reader asked for the file rather than
     * for its size, and a line padded out to a column holding nothing ends in whitespace.
     */
    @Test
    void namesAFileWhoseSizeCouldNotBeReadAndPadsOutNothingAfterIt() {
        String line = written(List.of(DOCX)).getFirst();
        assertTrue(line.contains("README.docx"), line);
        assertEquals(line.stripTrailing(), line);
    }

    @Test
    void countsTheFormatsInTheSummary() {
        List<String> lines = written(List.of(HTML, PDF, DOCX));
        String summary = lines.get(lines.size() - 2);
        assertTrue(summary.contains("Converted " + DOCUMENT), summary);
        assertTrue(summary.contains("3 output formats"), summary);
    }

    @Test
    void namesOneFormatInTheSingular() {
        List<String> lines = written(List.of(HTML));
        assertTrue(lines.get(lines.size() - 2).contains("1 output format,".replace(",", "")));
    }

    @Test
    void closesTheReportWithHowLongTheRunTook() {
        assertTrue(written(List.of(HTML)).getLast().contains("Conversion took 1m 12s"));
    }

    @Test
    void handsOutNoFileListACallerCanChange() {
        List<ProducedFile> handed = new ConversionReport(DOCUMENT, List.of(HTML), TOOK).produced();
        assertEquals(List.of(HTML), handed);
        assertTrue(handed.getClass().getName().contains("Immutable"), handed.getClass().getName());
    }

    private static List<String> written(List<ProducedFile> produced) {
        return new ConversionReport(DOCUMENT, produced, TOOK).text(PLAIN).lines().toList();
    }
}
