package eu.ciechanowiec.adocent.container;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.SafePath;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ContainerCommandTest {

    private static final String DOCUMENT = "README.adoc";

    @Test
    void namesACommandTakingNeitherAnInputNorAFurtherArgument() {
        ContainerCommand command = new ContainerCommand("rules");
        assertEquals(List.of(), command.inputs());
        assertEquals(List.of(), command.options());
        assertEquals("rules", command.name());
    }

    @Test
    void keepsTheInputsItWasGivenWhenTheListItWasGivenChangesAfterwards(@TempDir Path directory) {
        SafePath document = new SafePath(directory.resolve(DOCUMENT));
        List<SafePath> given = new ArrayList<>(List.of(document));
        ContainerCommand command = new ContainerCommand("lint", given, List.of());
        given.clear();
        assertEquals(List.of(document), command.inputs());
    }

    @Test
    void keepsTheOptionsItWasGivenWhenTheListItWasGivenChangesAfterwards() {
        List<String> given = new ArrayList<>(List.of("--format"));
        ContainerCommand command = new ContainerCommand("lint", List.of(), given);
        given.clear();
        assertEquals(List.of("--format"), command.options());
    }

    @Test
    void handsOutNoInputListACallerCanChange(@TempDir Path directory) {
        SafePath document = new SafePath(directory.resolve(DOCUMENT));
        List<SafePath> handed = new ContainerCommand("lint", List.of(document), List.of()).inputs();
        assertThrows(UnsupportedOperationException.class, handed::clear);
    }

    @Test
    void handsOutNoOptionListACallerCanChange() {
        List<String> handed = new ContainerCommand("lint", List.of(), List.of("--json")).options();
        assertThrows(UnsupportedOperationException.class, handed::clear);
    }
}
