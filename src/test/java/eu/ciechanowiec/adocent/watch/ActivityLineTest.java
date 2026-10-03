package eu.ciechanowiec.adocent.watch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.report.StreamConsole;
import eu.ciechanowiec.adocent.report.Terminal;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ActivityLineTest {

    private final ByteArrayOutputStream produced;

    private final ByteArrayOutputStream reported;

    ActivityLineTest() {
        this.produced = new ByteArrayOutputStream();
        this.reported = new ByteArrayOutputStream();
    }

    @Test
    void writesEveryLineOfTheReportToStandardOutput() {
        ActivityLine line = new ActivityLine(this.console(false));
        line.write("first");
        line.show(Optional.of("Updating README.adoc"));
        line.write("second");
        assertEquals("first\nsecond\n", this.produced.toString(StandardCharsets.UTF_8));
    }

    @Test
    void drawsTheProgressOnStandardErrorAndTakesItBackBeforeALineIsWritten() {
        ActivityLine line = new ActivityLine(this.console(true));
        line.show(Optional.of("Updating README.adoc"));
        line.write("updated");
        line.show(Optional.empty());
        String drawn = this.reported.toString(StandardCharsets.UTF_8);
        assertTrue(drawn.contains("Updating README.adoc"), drawn);
        assertEquals("updated\n", this.produced.toString(StandardCharsets.UTF_8));
    }

    @Test
    void drawsNoProgressWhileTheRunWaitsForAChange() {
        ActivityLine line = new ActivityLine(this.console(true));
        line.show(Optional.empty());
        line.write("waiting");
        assertEquals("", this.reported.toString(StandardCharsets.UTF_8));
    }

    private StreamConsole console(boolean decorated) {
        return StreamConsole.of(
            new PrintStream(this.produced, true, StandardCharsets.UTF_8),
            new PrintStream(this.reported, true, StandardCharsets.UTF_8),
            new Terminal(decorated, decorated)
        );
    }
}
