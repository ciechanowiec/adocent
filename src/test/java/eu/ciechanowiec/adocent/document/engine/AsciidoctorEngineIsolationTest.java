package eu.ciechanowiec.adocent.document.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import lombok.SneakyThrows;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.asciidoctor.ast.Document;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.extension.Treeprocessor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A conversion that prepares its document runs alone on the shared engine.
 *
 * <p>The preparation is registered into the whole runtime for the length of the conversion, so a
 * parse overlapping it would be prepared too. The conversion here holds its preparation open until it
 * is released, and a parse asked for meanwhile is seen waiting for it and is then read unprepared.
 * The parse can only end once the conversion has, so waiting for the parse waits for both.
 */
class AsciidoctorEngineIsolationTest {

    private static final String PREPARED = "prepared-by-the-conversion";

    private static final Duration PATIENCE = Duration.ofSeconds(20);

    private static final Duration STEADY = Duration.ofMillis(200);

    @Test
    @SneakyThrows
    void keepsAParseOutOfAConversionThatPreparesItsDocument(@TempDir Path workspace) {
        Path converted = workspace.resolve("converted.adoc");
        Files.writeString(converted, "= Converted\n\nA converted paragraph.\n");
        HeldPreparation preparation = new HeldPreparation();
        Thread.ofVirtual().start(() -> converted(converted, preparation));
        assertTrue(preparation.preparing().await(PATIENCE.toSeconds(), TimeUnit.SECONDS));
        CompletableFuture<StructuralNode> parsed = new CompletableFuture<>();
        Thread parsing = Thread.ofVirtual().start(() -> parsed.complete(parsedAside()));
        assertEquals(Thread.State.WAITING, settled(parsing));
        preparation.released().countDown();
        parsing.join(PATIENCE);
        assertFalse(parsed.join().getBlocks().getFirst().getRoles().contains(PREPARED));
    }

    private static void converted(Path document, Treeprocessor preparation) {
        new AsciidoctorEngine().converted(
            document.toFile(), Options.builder().safe(SafeMode.SAFE).toFile(false).build(), preparation
        );
    }

    private static StructuralNode parsedAside() {
        return new AsciidoctorEngine().loaded(
            "= Parsed\n\nA parsed paragraph.\n", Options.builder().safe(SafeMode.SAFE).build(), new ArrayList<>()
        );
    }

    /*
     * The state a thread settles in: waiting, once it has been seen waiting without a break for a
     * while, or whatever state it is in when the patience runs out. A thread can park for a moment on
     * its way to the engine, as loading a class can make it do, and it is running again before the
     * while has passed, so such a moment is not taken for the wait.
     */
    private static Thread.State settled(Thread thread) {
        Instant deadline = Instant.now().plus(PATIENCE);
        Instant waiting = Instant.now();
        for (Instant now = waiting; now.isBefore(deadline); now = Instant.now()) {
            waiting = waitingSince(thread, waiting, now);
            if (!now.isBefore(waiting.plus(STEADY))) {
                return Thread.State.WAITING;
            }
            Thread.onSpinWait();
        }
        return thread.getState();
    }

    /*
     * The moment the thread's unbroken wait began: the earlier moment while the thread still waits,
     * and the present one once it does not, so that a break starts the count again.
     */
    private static Instant waitingSince(Thread thread, Instant waiting, Instant now) {
        return thread.getState() == Thread.State.WAITING ? waiting : now;
    }

    /*
     * A preparation that marks every block it prepares and holds the conversion until released.
     */
    private static final class HeldPreparation extends Treeprocessor {

        private final CountDownLatch preparing;

        private final CountDownLatch released;

        private HeldPreparation() {
            this.preparing = new CountDownLatch(1);
            this.released = new CountDownLatch(1);
        }

        CountDownLatch preparing() {
            return this.preparing;
        }

        CountDownLatch released() {
            return this.released;
        }

        @Override
        @SneakyThrows
        public Document process(Document document) {
            document.getBlocks().forEach(block -> block.addRole(PREPARED));
            this.preparing.countDown();
            assertTrue(this.released.await(PATIENCE.toSeconds(), TimeUnit.SECONDS));
            return document;
        }
    }
}
