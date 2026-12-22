package eu.ciechanowiec.adocent.convert.pdf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.rendering.ConversionResources;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.SourceDocument;
import eu.ciechanowiec.adocent.convert.tree.CitationTree;
import eu.ciechanowiec.adocent.convert.tree.ExportTree;
import eu.ciechanowiec.adocent.document.engine.PrintedPages;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/*
 * The pages a lint estimates for a document against the pages a conversion prints for it.
 *
 * The estimate gives every kind of block the height the bundled PDF theme sets it at, so a change to
 * the theme, or to how the converter sets a block, moves the printed pages away from the estimate.
 * Each sample is a synthetic document of mostly one kind of block, long enough that its pages are
 * counted to within a few percent, and the estimate has to land within a tenth of what it prints.
 */
class PrintedPagesCalibrationTest {

    private static final double TOLERANCE = 0.1;

    private static final long SEED = 7;

    static Stream<Arguments> samples() {
        return Stream.<BiFunction<LayoutSamples, Path, String>>of(
            (samples, _) -> samples.prose(),
            (samples, _) -> samples.lists(),
            (samples, _) -> samples.listings(),
            (samples, _) -> samples.tables(),
            (samples, _) -> samples.frames(),
            (samples, _) -> samples.fields(),
            (samples, _) -> new CitedSamples(samples).notes(),
            (samples, _) -> new CitedSamples(samples).records(),
            (samples, _) -> samples.book(),
            LayoutSamples::pictures
        ).map(Arguments::of);
    }

    @ParameterizedTest
    @MethodSource("samples")
    void estimatesWithinATenthOfThePrintedPages(BiFunction<LayoutSamples, Path, String> sample, @TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath input = workspace.written(sample.apply(LayoutSamples.seeded(SEED), root));
        ParsedDocument parsed = workspace.parsed(input);
        int estimated = PrintedPages.of(parsed.document(), workspace.repository(), Optional.empty()).count();
        int printed = printed(workspace, input, parsed);
        assertTrue(
            Math.abs(estimated - printed) <= Math.max(1, printed * TOLERANCE),
            "estimated %d pages, printed %d".formatted(estimated, printed)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"= A Title Alone\n", "A line without a title.\n", "= A Book\n:doctype: book\n"})
    void givesEveryDocumentAtLeastOnePage(String text, @TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        ParsedDocument parsed = workspace.parsed(workspace.written(text));
        assertEquals(1, PrintedPages.of(parsed.document(), workspace.repository(), Optional.empty()).count());
    }

    @SneakyThrows
    private static int printed(ConvertWorkspace workspace, SafePath input, ParsedDocument parsed) {
        ConversionResources resources = workspace.resources();
        Path target = workspace.root().resolve("document.pdf");
        new PdfConversion(
            new SourceDocument(input),
            new ExportTree(new CitationTree(new CitationReading(parsed), false, true), resources, parsed), resources
        ).into(target);
        try (PDDocument document = Loader.loadPDF(target.toFile())) {
            return document.getNumberOfPages();
        }
    }
}
