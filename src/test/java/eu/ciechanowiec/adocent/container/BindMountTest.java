package eu.ciechanowiec.adocent.container;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BindMountTest {

    private static final String REPORT = "Raport 2024:25";

    private static final String TARGET = "/workspace";

    @Test
    void writesAMountTheContainerMayWriteWithoutTheReadOnlyMark(@TempDir Path root) {
        Path source = root.resolve(REPORT);
        assertEquals(
            "type=bind,\"source=%s\",target=/workspace".formatted(source),
            new BindMount(source, TARGET, false).option()
        );
    }

    @Test
    void writesAMountTheContainerMayOnlyReadWithTheReadOnlyMark(@TempDir Path root) {
        Path source = root.resolve(REPORT);
        assertEquals(
            "type=bind,\"source=%s\",target=/workspace,readonly".formatted(source),
            new BindMount(source, TARGET, true).option()
        );
    }

    @Test
    void doublesAQuotationMarkSoTheSourceStaysOneField(@TempDir Path root) {
        assertEquals(
            "type=bind,\"source=%s/Notes, \"\"drafts\"\"\",target=/workspace".formatted(root),
            new BindMount(root.resolve("Notes, \"drafts\""), TARGET, false).option()
        );
    }
}
