package eu.ciechanowiec.adocent.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;

/**
 * What a process says on its standard error stream while muted is lost, and what it says after is
 * heard.
 *
 * <p>The stream of a process can be read only from outside it, so the proof starts a process of
 * its own, one that speaks once while muted and once after, and reads what arrives.
 */
class MutedErrorStreamTest {

    private static final String ANSWER = "heard";

    private static final String NATIVE_ACCESS = "--enable-native-access=ALL-UNNAMED";

    private static final String CLASSPATH = "-cp";

    @Test
    @SneakyThrows
    void losesWhatIsSaidWhileMutedAndHearsWhatIsSaidAfter() {
        Process voice = new ProcessBuilder(
            ProcessHandle.current().info().command().orElseThrow(),
            NATIVE_ACCESS,
            CLASSPATH,
            System.getProperty("java.class.path"),
            ErrorStreamVoice.class.getName()
        ).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        String heard = read(voice);
        assertEquals(List.of(ErrorStreamVoice.HEARD), heard.lines().toList());
    }

    @SneakyThrows
    private static String read(Process voice) {
        try (InputStream errors = voice.getErrorStream()) {
            String heard = new String(errors.readAllBytes(), StandardCharsets.UTF_8);
            voice.waitFor();
            return heard;
        }
    }

    @Test
    void handsBackTheValueComputedWhileMuted() {
        assertEquals(ANSWER, MutedErrorStream.muted(() -> ANSWER));
    }
}
