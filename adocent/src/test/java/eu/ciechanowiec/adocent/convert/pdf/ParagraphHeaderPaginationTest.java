package eu.ciechanowiec.adocent.convert.pdf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.rendering.ConversionResources;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.SourceDocument;
import eu.ciechanowiec.adocent.convert.tree.CitationTree;
import eu.ciechanowiec.adocent.convert.tree.ExportTree;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Page boundaries of the supplied synthetic list continuations and floating notes.
 */
class ParagraphHeaderPaginationTest {

    private static final String TEXT = "text";

    private static final String HEADER = "Reason 3";

    private static final String OPENING = "Explanation 3 begins here.";

    private static final String DETAIL
        = "The record keeps the inspection traceable and gives the next inspector the required context. ";

    private static final int LONG_BODY = 100;

    @Test
    void keepsEveryHeaderWithItsOpeningAcrossFloatingFootnoteReservations(@TempDir Path root) {
        List<String> pages = rendered(root, fixture(root));
        for (int number = 1; number <= 3; number++) {
            assertEquals(pageOf(pages, "Action " + number), pageOf(pages, "Task " + number + " begins here."));
            assertEquals(pageOf(pages, "Reason " + number), pageOf(pages, "Explanation " + number + " begins here."));
        }
        assertTrue(pages.size() > 1, pages.toString());
    }

    @Test
    void leavesAHeaderAndBodyThatAlreadyFitOnTheirPage(@TempDir Path root) {
        String source = fixture(root);
        String opening = source.substring(0, source.indexOf(". *Action 2*"));
        List<String> pages = rendered(root, opening);
        assertEquals(1, pages.size(), pages.toString());
        assertEquals(pageOf(pages, "Reason 1"), pageOf(pages, "Explanation 1 begins here."));
    }

    @Test
    void keepsTheOpeningButLetsALongBodyContinueAcrossPages(@TempDir Path root) {
        String source = fixture(root).replace(OPENING, OPENING + " " + DETAIL.repeat(LONG_BODY));
        List<String> pages = rendered(root, source);
        assertEquals(pageOf(pages, HEADER), pageOf(pages, OPENING));
        assertTrue(pages.size() - 1 > pageOf(pages, OPENING), pages.toString());
        assertTrue(pages.getLast().contains("layout test"), pages.toString());
    }

    @ParameterizedTest
    @ValueSource(ints = {21, 22, 23})
    void keepsASectionHeadingWithItsParagraphHeaderAndOpening(int padding, @TempDir Path root) {
        String source = "= Synthetic section pagination\n:notitle:\n\nOpening.footnote:[Short note.]\n\n"
            + "Padding paragraph.\n\n".repeat(padding)
            + "[%breakable]\n== Following inspection\n\n. *Action*\n+\nTask begins here.\n";
        List<String> pages = rendered(root, source);
        assertEquals(pageOf(pages, "Following inspection"), pageOf(pages, "Task begins here."));
        assertEquals(pageOf(pages, "Action"), pageOf(pages, "Task begins here."));
    }

    @SneakyThrows
    private static String fixture(Path root) {
        return Files.readString(ConvertWorkspace.at(root).carried("paragraph-headers.adoc").value());
    }

    private static List<String> rendered(Path root, CharSequence source) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath input = workspace.written(source);
        ParsedDocument parsed = workspace.parsed(input);
        ConversionResources resources = workspace.resources();
        new PdfConversion(
            new SourceDocument(input),
            new ExportTree(new CitationTree(new CitationReading(parsed), false, true), resources, parsed), resources
        ).into(root.resolve("notes.pdf"));
        JsonNode evidence = new FootnoteEvidence(root).read();
        return evidence.get("pages").valueStream().map(page -> page.get(TEXT).asString()).toList();
    }

    private static int pageOf(List<String> pages, String text) {
        return pages.indexOf(pages.stream().filter(page -> page.contains(text)).findFirst().orElseThrow());
    }
}
