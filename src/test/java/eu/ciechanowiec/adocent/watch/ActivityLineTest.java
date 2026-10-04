package eu.ciechanowiec.adocent.watch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.report.StreamConsole;
import eu.ciechanowiec.adocent.report.Terminal;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ActivityLineTest {

    private static final int SHOWN = 15;

    private static final String ERASED = "\033[15F\033[J";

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

    @Test
    void writesOverTheShownTimedLinesWithTheFifteenNewestOnATerminal() {
        ActivityLine line = new ActivityLine(this.console(true));
        line.write("Watching README.adoc");
        IntStream.rangeClosed(1, SHOWN + 1).forEach(index -> line.timed("timed " + index));
        String written = this.produced.toString(StandardCharsets.UTF_8);
        assertEquals(
            ERASED + timed(2, SHOWN + 1).replaceAll("(?m)^(timed \\d+)$", "\033[?7l$1\033[?7h"),
            written.substring(written.indexOf(ERASED))
        );
        assertTrue(written.startsWith("Watching README.adoc\n"), written);
    }

    @Test
    void keepsEveryTimedLineWhereStandardOutputIsNoTerminal() {
        ActivityLine line = new ActivityLine(this.console(false));
        line.write("Watching README.adoc");
        IntStream.rangeClosed(1, SHOWN + 1).forEach(index -> line.timed("timed " + index));
        assertEquals(
            "Watching README.adoc\n" + timed(1, SHOWN + 1), this.produced.toString(StandardCharsets.UTF_8)
        );
    }

    private static String timed(int first, int last) {
        return IntStream.rangeClosed(first, last)
            .mapToObj(index -> "timed " + index + "\n")
            .collect(Collectors.joining());
    }

    private StreamConsole console(boolean decorated) {
        return StreamConsole.of(
            new PrintStream(this.produced, true, StandardCharsets.UTF_8),
            new PrintStream(this.reported, true, StandardCharsets.UTF_8),
            new Terminal(decorated, decorated)
        );
    }
}
