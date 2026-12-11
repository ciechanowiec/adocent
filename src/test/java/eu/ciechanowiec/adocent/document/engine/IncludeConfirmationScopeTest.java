package eu.ciechanowiec.adocent.document.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import lombok.SneakyThrows;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.asciidoctor.ast.Block;
import org.asciidoctor.ast.StructuralNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The confirmation parse answers only its own include directives on the shared engine.
 *
 * <p>The processor that answers the directives of the confirmation parse is registered on the engine
 * every document is read with. An ordinary parse running on another thread while it is registered,
 * and any parse after it, reads its include directives the ordinary way and takes the included file.
 */
class IncludeConfirmationScopeTest {

    private static final String BOOK = "= Title\n\ninclude::chapter.adoc[]\n";

    private static final String CHAPTER = "The chapter paragraph.";

    @Test
    @SneakyThrows
    void leavesEveryOtherParseToTheOrdinaryIncludeProcessing(@TempDir Path workspace) {
        Files.writeString(workspace.resolve("chapter.adoc"), CHAPTER + "\n");
        AtomicReference<String> during = new AtomicReference<>("");
        AtomicReference<String> handed = new AtomicReference<>("");
        new AsciidoctorEngine().preprocessed(
            "= Title\n\ninclude::elsewhere.adoc[]\n",
            (name, position) -> {
                handed.set(name + ":" + position);
                joined(Thread.ofVirtual().start(() -> during.set(ordinary(workspace))));
                return List.of();
            }
        );
        assertEquals(List.of(":3", CHAPTER, CHAPTER), List.of(handed.get(), during.get(), ordinary(workspace)));
    }

    @SneakyThrows
    private static void joined(Thread thread) {
        thread.join();
    }

    private static String ordinary(Path workspace) {
        StructuralNode root = new AsciidoctorEngine().loaded(
            BOOK, Options.builder().safe(SafeMode.SAFE).baseDir(workspace.toFile()).build(), new ArrayList<>()
        );
        return ((Block) root.getBlocks().getFirst()).getSource();
    }
}
