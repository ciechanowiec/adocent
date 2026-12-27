package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.wordml.ArchiveParts;
import eu.ciechanowiec.adocent.convert.docx.wordml.DocxArchive;
import eu.ciechanowiec.adocent.convert.docx.wordml.WordRun;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.StagedResources;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.resource.JarVersion;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What a conversion of one document into several formats leaves behind it.
 *
 * <p>Every stage runs for real here, the DOCX writer among them, so the formatting of the DOCX runs
 * over what the writer really writes.
 *
 * <p>The document is the fixture kept beside the tests, which cites a source, reuses a citation,
 * shows a picture and closes with a bibliography, so a run over it reads every part of the pipeline
 * a plain document would leave untouched.
 */
class ConversionRunTest {

    private static final String DOCUMENT = "fixture.adoc";

    private static final String PICTURE = "picture.png";

    private static final String STALE = "what an earlier run wrote";

    private static final String WRITTEN = "fixture.docx";

    private static final String BROKEN = """
        convert:
          docx:
            referenceDocument: broken.docx
        """;

    private static final Map<OutputFormat, String> OPENINGS = Map.of(
        OutputFormat.HTML, "<!DOCTYPE html>", OutputFormat.PDF, "%PDF", OutputFormat.DOCX, "PK"
    );

    @Test
    void writesOneReadableFileForEveryFormatItIsAsked(@TempDir Path root) {
        run(root).produced(EnumSet.allOf(OutputFormat.class), OutputPlacement.beside());
        assertEquals(List.of("fixture.html", "fixture.pdf", WRITTEN), readable(root));
    }

    @Test
    void finishesThePdfWithTheRecompressionIntoObjectStreams(@TempDir Path root) {
        run(root).produced(EnumSet.of(OutputFormat.PDF), OutputPlacement.beside());
        String written = read(root.resolve("fixture.pdf"));
        assertTrue(written.startsWith("%PDF-1.5"), written.substring(0, "%PDF-1.5".length()));
        assertTrue(written.contains("/ObjStm"));
    }

    /*
     * The DOCX fails for a real reason: the configured reference document is no DOCX archive. The
     * HTML is declared first, so it is replaced before the DOCX stops the run.
     */
    @Test
    void keepsTheFileOfARefusedFormatAndReplacesTheFileOfOneThatFinished(@TempDir Path root) {
        configuredBroken(root);
        written(root.resolve("broken.docx"));
        ConversionRun run = run(root);
        written(root.resolve("fixture.html"));
        written(root.resolve(WRITTEN));
        assertThrows(
            FailedRunException.class,
            () -> run.produced(List.of(OutputFormat.DOCX, OutputFormat.HTML), OutputPlacement.beside())
        );
        assertEquals(List.of(WRITTEN), untouched(root));
    }

    @Test
    void leavesNoScratchFileBesideARefusedDocx(@TempDir Path root) {
        configuredBroken(root);
        written(root.resolve("broken.docx"));
        ConversionRun run = run(root);
        assertThrows(
            FailedRunException.class, () -> run.produced(EnumSet.of(OutputFormat.DOCX), OutputPlacement.beside())
        );
        try (Stream<Path> listed = Files.list(root)) {
            assertEquals(
                List.of(), listed.map(path -> path.getFileName().toString()).filter(name -> name.endsWith(".part"))
                    .toList()
            );
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    @Test
    void writesTheSameArchiveEveryTimeItConvertsTheSameDocument(@TempDir Path root, @TempDir Path aside) {
        ConversionRun run = run(root);
        run.produced(EnumSet.of(OutputFormat.DOCX), OutputPlacement.beside());
        ArchiveParts first = new ArchiveParts(moved(root.resolve(WRITTEN), aside.resolve("first.docx")));
        run.produced(EnumSet.of(OutputFormat.DOCX), OutputPlacement.beside());
        ArchiveParts second = new ArchiveParts(root.resolve(WRITTEN));
        assertEquals(List.of(), first.differingFrom(second));
        assertEquals(first.all().keySet(), second.all().keySet());
    }

    @Test
    void writesAWordDocumentOutOfTheDocbook(@TempDir Path root) {
        run(root).produced(EnumSet.of(OutputFormat.DOCX), OutputPlacement.beside());
        DocxArchive archive = DocxArchive.read(root.resolve(WRITTEN));
        assertTrue(
            archive.text("[Content_Types].xml").contains("wordprocessingml.document.main+xml"),
            archive.text("[Content_Types].xml")
        );
        assertTrue(WordRun.text(archive.text("word/document.xml")).contains("The heading above this paragraph"));
    }

    @Test
    void stylesTheArchiveAfterTheCarriedReferenceDocument(@TempDir Path root) {
        run(root).produced(EnumSet.of(OutputFormat.DOCX), OutputPlacement.beside());
        DocxArchive written = DocxArchive.read(root.resolve(WRITTEN));
        DocxArchive carried = DocxArchive.read(StagedResources.reference());
        assertEquals(carried.text("word/theme/theme1.xml"), written.text("word/theme/theme1.xml"));
        assertEquals(carried.text("word/fontTable.xml"), written.text("word/fontTable.xml"));
        assertTrue(written.text("word/styles.xml").contains("w:styleId=\"TableCaption\""));
    }

    private static ConversionRun run(Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        workspace.carried(PICTURE);
        SafePath document = workspace.carried(DOCUMENT);
        return new ConversionRun(ProjectRuleSet.of(root), document);
    }

    /*
     * Configures the workspace to convert to DOCX with the reference document broken.docx.
     */
    private static void configuredBroken(Path root) {
        ConvertWorkspace.at(root);
        try {
            Files.writeString(
                root.resolve(".adocent/adocent.yaml"), "version: " + new JarVersion().reported() + "\n" + BROKEN
            );
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    /*
     * The names of the output files that really open as the format they are named for, in the order
     * the formats are declared in.
     */
    private static List<String> readable(Path root) {
        return Stream.of(OutputFormat.values())
            .filter(format -> opens(root.resolve(named(format)), OPENINGS.getOrDefault(format, "")))
            .map(ConversionRunTest::named)
            .toList();
    }

    /*
     * The names of the output files an earlier run left that this one did not replace.
     */
    private static List<String> untouched(Path root) {
        return Stream.of(OutputFormat.values())
            .filter(format -> opens(root.resolve(named(format)), STALE))
            .map(ConversionRunTest::named)
            .toList();
    }

    private static String named(OutputFormat format) {
        return "fixture.%s".formatted(format.label());
    }

    private static boolean opens(Path file, String opening) {
        return !opening.isEmpty() && Files.isRegularFile(file) && read(file).startsWith(opening);
    }

    private static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.ISO_8859_1);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static void written(Path file) {
        try {
            Files.writeString(file, STALE);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static Path moved(Path file, Path target) {
        try {
            return Files.move(file, target);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
