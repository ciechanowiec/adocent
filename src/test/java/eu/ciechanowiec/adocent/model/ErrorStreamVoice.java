package eu.ciechanowiec.adocent.model;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;

/**
 * A process that speaks on the standard error stream once while muted and once after.
 *
 * <p>What reaches the stream of the process can be read only from outside it, so the test that
 * proves the muting starts this as a process of its own and reads what it says. It speaks through
 * the device of the stream, which is the descriptor the muting moves, rather than through a stream
 * object a test harness may have replaced.
 */
@UtilityClass
final class ErrorStreamVoice {

    static final String MUTED = "muted";

    static final String HEARD = "heard";

    private static final Path DEVICE = Path.of("/dev/stderr");

    private static final String LINE_BREAK = "\n";

    static void main(String[] arguments) {
        MutedErrorStream.muted(() -> said(MUTED));
        said(HEARD);
    }

    @SneakyThrows
    private static void said(String line) {
        try (OutputStream device = Files.newOutputStream(DEVICE, StandardOpenOption.WRITE)) {
            device.write((line + LINE_BREAK).getBytes(StandardCharsets.UTF_8));
        }
    }
}
