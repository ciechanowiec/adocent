package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.SafePath;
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
 * <p>Every stage adocent owns runs for real here. The one thing standing in for a program adocent
 * does not carry is Pandoc, whose place is taken by a recording executable that answers with a
 * rendering the real Pandoc produced from this same document, so the formatting of the DOCX still
 * runs over what Pandoc really writes.
 *
 * <p>The document is the fixture kept beside the tests, which cites a source, reuses a citation,
 * shows a picture and closes with a bibliography, so a run over it reads every part of the pipeline
 * a plain document would leave untouched.
 */
class ConversionRunTest {

    private static final String DOCUMENT = "fixture.adoc";

    private static final String PICTURE = "picture.png";

    private static final String RENDERED = "pandoc.docx";

    private static final String STALE = "what an earlier run wrote";

    private static final String REFERENCE = "--reference-doc=";

    private static final Map<OutputFormat, String> OPENINGS = Map.of(
        OutputFormat.HTML, "<!DOCTYPE html>", OutputFormat.PDF, "%PDF", OutputFormat.DOCX, "PK"
    );

    @Test
    void writesOneReadableFileForEveryFormatItIsAsked(@TempDir Path root, @TempDir Path aside) {
        run(root, RecordingPandoc.answering(aside, rendering(aside)))
            .produced(EnumSet.allOf(OutputFormat.class));
        assertEquals(List.of("fixture.html", "fixture.pdf", "fixture.docx"), readable(root));
    }

    @Test
    void finishesThePdfWithTheRecompressionIntoObjectStreams(@TempDir Path root, @TempDir Path aside) {
        run(root, RecordingPandoc.answering(aside, rendering(aside))).produced(EnumSet.of(OutputFormat.PDF));
        String written = read(root.resolve("fixture.pdf"));
        assertTrue(written.startsWith("%PDF-1.5"), written.substring(0, "%PDF-1.5".length()));
        assertTrue(written.contains("/ObjStm"));
    }

    @Test
    void keepsTheFileOfARefusedFormatAndReplacesTheFileOfOneThatFinished(
        @TempDir Path root, @TempDir Path aside
    ) {
        ConversionRun run = run(root, RecordingPandoc.refusing(aside, "no such reference"));
        written(root.resolve("fixture.html"));
        written(root.resolve("fixture.docx"));
        assertThrows(
            FailedRunException.class,
            () -> run.produced(List.of(OutputFormat.DOCX, OutputFormat.HTML))
        );
        assertEquals(List.of("fixture.docx"), untouched(root));
    }

    @Test
    void writesTheSameArchiveEveryTimeItConvertsTheSameDocument(@TempDir Path root, @TempDir Path aside) {
        ConversionRun run = run(root, RecordingPandoc.answering(aside, rendering(aside)));
        run.produced(EnumSet.of(OutputFormat.DOCX));
        ArchiveParts first = new ArchiveParts(moved(root.resolve("fixture.docx"), aside.resolve("first.docx")));
        run.produced(EnumSet.of(OutputFormat.DOCX));
        assertEquals(List.of(), first.differingFrom(new ArchiveParts(root.resolve("fixture.docx"))));
    }

    @Test
    void asksPandocToReadDocbookAndWriteDocx(@TempDir Path root, @TempDir Path aside) {
        RecordingPandoc pandoc = RecordingPandoc.answering(aside, rendering(aside));
        run(root, pandoc).produced(EnumSet.of(OutputFormat.DOCX));
        assertEquals(List.of("--from", "docbook", "--to", "docx"), pandoc.recorded().subList(0, 4));
    }

    @Test
    void asksPandocToStyleTheArchiveAfterTheCarriedReferenceDocument(@TempDir Path root, @TempDir Path aside) {
        RecordingPandoc pandoc = RecordingPandoc.answering(aside, rendering(aside));
        run(root, pandoc).produced(EnumSet.of(OutputFormat.DOCX));
        assertEquals(
            List.of("reference.docx"),
            pandoc.recorded()
                .stream()
                .filter(argument -> argument.startsWith(REFERENCE))
                .map(argument -> argument.substring(argument.lastIndexOf('/') + 1))
                .toList()
        );
    }

    private static ConversionRun run(Path root, RecordingPandoc pandoc) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        workspace.carried(PICTURE);
        SafePath document = workspace.carried(DOCUMENT);
        return new ConversionRun(ProjectRuleSet.of(root), document, pandoc.command());
    }

    private static Path rendering(Path aside) {
        return ConvertWorkspace.copied(RENDERED, aside.resolve(RENDERED));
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
