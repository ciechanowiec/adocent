package eu.ciechanowiec.adocent.watch;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.preview.FileDigests;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;

class UpdateScheduleTest {

    private static final FileDigests FIRST = FileDigests.of(Map.of("README.adoc", "first"));

    private static final FileDigests SECOND = FileDigests.of(Map.of("README.adoc", "second"));

    private static final FileDigests THIRD = FileDigests.of(Map.of("README.adoc", "third"));

    private static final FileDigests WIDER = FileDigests.of(Map.of("README.adoc", "first", "part.adoc", "part"));

    private static final Instant START = Instant.parse("2026-10-03T12:00:00Z");

    private static final Duration SHORTLY = Duration.ofMillis(200);

    private static final Duration MUCH_LATER = Duration.ofSeconds(30);

    @Test
    void isDueAtOnceForTheFirstReading() {
        assertTrue(UpdateSchedule.from(FIRST).due(START));
    }

    @Test
    void isNotDueForAStateAnUpdateAlreadyConverted() {
        UpdateSchedule converted = UpdateSchedule.from(FIRST).started();
        assertFalse(converted.observed(FIRST, START.plusSeconds(5)).due(START.plusSeconds(10)));
    }

    @Test
    void waitsForTheQuietPeriodAfterAChange() {
        UpdateSchedule changed = UpdateSchedule.from(FIRST).started().observed(SECOND, START);
        assertFalse(changed.due(START.plus(UpdateSchedule.QUIET).minusMillis(1)));
        assertTrue(changed.due(START.plus(UpdateSchedule.QUIET)));
    }

    @Test
    void startsTheQuietPeriodAgainOnEveryFurtherChange() {
        UpdateSchedule burst = UpdateSchedule.from(FIRST).started()
            .observed(SECOND, START)
            .observed(THIRD, START.plus(SHORTLY));
        assertFalse(burst.due(START.plus(UpdateSchedule.QUIET)));
        assertTrue(burst.due(START.plus(SHORTLY).plus(UpdateSchedule.QUIET)));
    }

    @Test
    void keepsTheMomentOfAChangeWhileTheStateStandsStill() {
        UpdateSchedule changed = UpdateSchedule.from(FIRST).started().observed(SECOND, START);
        UpdateSchedule again = changed.observed(SECOND, START.plus(MUCH_LATER));
        assertTrue(again.due(START.plus(UpdateSchedule.QUIET)));
    }

    @Test
    void isDueAgainWhenTheFilesChangeBackAfterAnUpdate() {
        UpdateSchedule back = UpdateSchedule.from(FIRST).started()
            .observed(SECOND, START).started()
            .observed(FIRST, START.plusSeconds(1));
        assertTrue(back.due(START.plusSeconds(2)));
    }

    @Test
    void isNotDueForFilesTheUpdateReadBesideTheOnesItStartedWith() {
        UpdateSchedule finished = UpdateSchedule.from(FIRST).started().finished(WIDER);
        assertFalse(finished.observed(WIDER, START).due(START.plus(MUCH_LATER)));
    }

    @Test
    void isDueWhenAFileTheUpdateReadIsKnownInAnotherState() {
        UpdateSchedule finished = UpdateSchedule.from(FIRST).started().finished(FIRST);
        assertTrue(finished.observed(WIDER, START).due(START.plus(UpdateSchedule.QUIET)));
    }
}
