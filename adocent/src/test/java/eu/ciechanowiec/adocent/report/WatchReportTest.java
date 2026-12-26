package eu.ciechanowiec.adocent.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class WatchReportTest {

    private static final WatchReport REPORT = new WatchReport("README.adoc");

    private static final Decoration PLAIN = new Decoration(false);

    private static final Decoration COLORED = new Decoration(true);

    private static final LocalTime AT = LocalTime.of(9, 5, 7);

    private static final String ADDRESS = "http://127.0.0.1:53817/";

    private static final Duration UPDATE_TOOK = Duration.ofMillis(1500);

    private static final Duration RUN_TOOK = Duration.ofSeconds(125);

    @Test
    void opensWithTheDocumentTheAddressAndHowToStop() {
        assertEquals(
            "Watching README.adoc\n  Preview at http://127.0.0.1:53817/\n  Press Ctrl+C to stop",
            REPORT.opened(ADDRESS, PLAIN)
        );
    }

    @Test
    void asksTheReaderToOpenTheAddressWhenNoBrowserOpenedIt() {
        assertEquals("No browser opened, so open http://127.0.0.1:53817/ in one", REPORT.unopened(ADDRESS, "", PLAIN));
    }

    @Test
    void addsWhatTheLauncherSaidWhenNoBrowserOpenedTheAddress() {
        assertEquals(
            "No browser opened, so open http://127.0.0.1:53817/ in one (xdg-open: no method available)",
            REPORT.unopened(ADDRESS, "xdg-open: no method available", PLAIN)
        );
    }

    @Test
    void addsNothingForALauncherThatSaidOnlySpace() {
        assertEquals("No browser opened, so open http://127.0.0.1:53817/ in one", REPORT.unopened(ADDRESS, " ", PLAIN));
    }

    @Test
    void statesWhenAnUpdateFinishedAndHowLongItTook() {
        assertEquals("  09:05:07 Updated in 1.5s", REPORT.updated(AT, new Elapsed(UPDATE_TOOK), PLAIN));
    }

    @Test
    void statesWhatStoppedAFailedUpdate() {
        assertEquals(
            "  09:05:07 Update failed after 1.5s: The include leaves",
            REPORT.failed(AT, new Elapsed(UPDATE_TOOK), "The include leaves", PLAIN)
        );
    }

    @Test
    void countsTheFindingsOfALintByEverySeverity() {
        assertEquals("  09:05:07 Lint found 1 error and 3 warnings", REPORT.linted(AT, 1, 3, PLAIN));
    }

    @Test
    void marksALintThatFoundNothingAsASuccess() {
        assertTrue(REPORT.linted(AT, 0, 0, COLORED).contains(COLORED.succeeded()));
        assertTrue(REPORT.linted(AT, 2, 0, COLORED).contains(COLORED.warned()));
    }

    @Test
    void statesWhatStoppedALint() {
        assertEquals(
            "  09:05:07 Lint failed: The vocabulary is missing", REPORT.unlinted(AT, "The vocabulary is missing", PLAIN)
        );
    }

    @Test
    void closesWithTheUpdatesAndHowLongTheRunTook() {
        assertEquals(
            "\nStopped watching README.adoc after 4 successful updates and 1 failed update\n  Watch took 2m 5s",
            REPORT.closed(4, 1, new Elapsed(RUN_TOOK), PLAIN)
        );
    }

    @Test
    void colorsTheOpeningWhereTheStreamTakesColor() {
        assertTrue(REPORT.opened(ADDRESS, COLORED).contains(COLORED.cyan(ADDRESS)));
    }
}
