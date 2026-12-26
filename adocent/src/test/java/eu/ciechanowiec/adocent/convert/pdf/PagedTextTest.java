package eu.ciechanowiec.adocent.convert.pdf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.rendering.ConversionResources;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.StagedResources;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.SneakyThrows;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.asciidoctor.Attributes;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * A listing longer than its page is drawn whole, in order, with every page filled.
 */
class PagedTextTest {

    private static final int LINES = 700;

    private static final Pattern NUMBERED = Pattern.compile("entry(\\d+)x");

    /*
     * The pages of ordinary size need many boxes to draw the listing, and the last one is high enough
     * for more lines than any ordinary page holds. The other kind of listing is cut into a fragment
     * for every token and, with its Polish words, into more of them wherever the font changes.
     */
    @ParameterizedTest
    @CsvSource({"842, false, 10", "842, true, 4", "14000, false, 10"})
    void drawsEveryLineOnceAndFillsEveryPage(int height, boolean highlighted, int size, @TempDir Path root) {
        List<List<Integer>> pages = pages(root, height, highlighted, size);
        assertEquals(
            IntStream.range(0, LINES).boxed().toList(), pages.stream().flatMap(List::stream).toList()
        );
        List<Integer> full = pages.stream().map(List::size).filter(lines -> lines > 0).toList();
        int most = full.stream().max(Integer::compare).orElseThrow();
        assertTrue(
            full.subList(1, Math.max(1, full.size() - 1)).stream().allMatch(lines -> lines == most), full.toString()
        );
        assertTrue(full.size() == 1 || full.getFirst() + full.get(1) > most, full.toString());
    }

    @SneakyThrows
    private static List<List<Integer>> pages(Path root, int height, boolean highlighted, int size) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        String listing = IntStream.range(0, LINES)
            .mapToObj("String entry%dx = \"zażółć\";"::formatted).collect(Collectors.joining("\n"));
        workspace.written(
            """
                = Listing
                :notitle:
                :source-highlighter: rouge

                %s
                ----
                %s
                ----
                """.formatted(highlighted ? "[source,java]" : "[listing]", listing)
        );
        Path theme = workspace.written("paged.yml", theme(height, size)).value();
        rendered(workspace, theme);
        try (PDDocument document = Loader.loadPDF(root.resolve("listing.pdf").toFile())) {
            return IntStream.rangeClosed(1, document.getNumberOfPages()).mapToObj(page -> entries(document, page))
                .toList();
        }
    }

    @SneakyThrows
    private static List<Integer> entries(PDDocument document, int page) {
        PDFTextStripper stripper = new PDFTextStripper();
        stripper.setStartPage(page);
        stripper.setEndPage(page);
        return NUMBERED.matcher(stripper.getText(document)).results()
            .map(MatchResult::group).map(entry -> Integer.valueOf(entry.replaceAll("\\D", ""))).toList();
    }

    private static String theme(int height, int size) {
        return """
            extends: default
            page:
              size: [600, %d]
            code:
              font-size: %d
            """.formatted(height, size);
    }

    private static void rendered(ConvertWorkspace workspace, Path theme) {
        ConversionResources resources = workspace.resources();
        Attributes attributes = Attributes.builder()
            .attribute("pdf-theme", theme.toString())
            .attribute("pdf-themesdir", resources.themes().toString())
            .attribute("pdf-fontsdir", StagedResources.fonts() + ",GEM_FONTS_DIR")
            .build();
        Options options = Options.builder().backend("pdf").safe(SafeMode.UNSAFE).standalone(true)
            .baseDir(workspace.root().toFile()).toFile(workspace.root().resolve("listing.pdf").toFile())
            .attributes(attributes).build();
        StyledEngine.engine().rendered(workspace.root().resolve("document.adoc").toFile(), options);
    }
}
