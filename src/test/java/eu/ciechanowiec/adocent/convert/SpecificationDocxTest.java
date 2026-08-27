package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The third output format of the specification of this project.
 *
 * <p>HTML and PDF are produced inside the process and are read where the other two end-to-end
 * readings are. DOCX leaves the process for a program adocent does not carry, and a reading that
 * needed the real one would answer differently on a host that has it and a host that does not, so
 * the boundary is crossed into the recording program the conversion tests already cross it into.
 * Everything adocent owns on either side of that boundary is therefore exercised over the real
 * specification, and the one thing that is stood in for is the one thing adocent does not own.
 */
class SpecificationDocxTest {

    private static final String RENDERING = "pandoc.docx";

    private static final String OUTPUT = "--output";

    @Test
    @SneakyThrows
    void producesTheDocxOfTheSpecificationBesideIt(@TempDir Path workspace, @TempDir Path aside) {
        RecordingPandoc pandoc = RecordingPandoc.answering(
            aside, ConvertWorkspace.copied(RENDERING, aside.resolve(RENDERING))
        );
        Path produced = SpecificationWorkspace.at(workspace).docx(pandoc);
        assertTrue(Files.isRegularFile(produced), produced.toString());
        assertTrue(Files.size(produced) > 0, produced.toString());
        assertTrue(pandoc.recorded().contains(OUTPUT), pandoc.recorded().toString());
    }
}
