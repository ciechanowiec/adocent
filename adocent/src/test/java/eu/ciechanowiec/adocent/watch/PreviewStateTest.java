package eu.ciechanowiec.adocent.watch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class PreviewStateTest {

    private static final String DOCUMENT = "README.adoc";

    private static final JsonNode MARKS = JsonMapper.shared().readTree("[[\"README.adoc\",3]]");

    private static final JsonNode FINDINGS = JsonMapper.shared().readTree("[{\"severity\":\"error\"}]");

    private static final JsonNode CHANGES = JsonMapper.shared().readTree(
        "[{\"path\":\"README.adoc\",\"line\":3,\"count\":0,\"removed\":2,\"was\":[\"a\",\"b\"],\"now\":[]}]"
    );

    private static final JsonNode PICTURES = JsonMapper.shared().readTree(
        "[{\"path\":\"a.png\",\"now\":\"/a.png?update=2\",\"added\":true,\"uses\":[[\"README.adoc\",4]]}]"
    );

    private static final ShownRendering SHOWN = new ShownRendering(
        2, "/README.html?update=2", "09:05:07", MARKS, CHANGES, PICTURES
    );

    private static final Duration BRIEFLY = Duration.ofMillis(50);

    private static final Duration PATIENTLY = Duration.ofSeconds(5);

    @Test
    void writesAStateWithNothingRenderedWithoutARendering() {
        JsonNode written = read(PreviewState.initial(DOCUMENT).updateStarted());
        assertEquals(DOCUMENT, written.path("document").asString());
        assertTrue(written.path("updating").asBoolean());
        assertTrue(written.path("rendering").isMissingNode());
    }

    @Test
    void writesTheRenderingAnOpenPreviewLoads() {
        JsonNode written = read(PreviewState.initial(DOCUMENT).updateStarted().rendered(SHOWN));
        assertEquals("/README.html?update=2", written.path("rendering").path("url").asString());
        assertEquals(MARKS, written.path("rendering").path("marks"));
        assertEquals(CHANGES, written.path("rendering").path("changes"));
        assertEquals(PICTURES, written.path("rendering").path("pictures"));
        assertFalse(written.path("updating").asBoolean());
        assertTrue(written.path("linting").asBoolean());
    }

    @Test
    void keepsTheLatestRenderingWhenAnUpdateFails() {
        JsonNode written = read(PreviewState.initial(DOCUMENT).rendered(SHOWN).updateStarted().failed("broken"));
        assertEquals("broken", written.path("failure").asString());
        assertEquals(2, written.path("rendering").path("update").asLong());
    }

    @Test
    void clearsTheFailureOnceAnUpdateRendersAgain() {
        PreviewState state = PreviewState.initial(DOCUMENT).failed("broken").rendered(SHOWN);
        assertEquals(Optional.empty(), state.update().failure());
    }

    @Test
    void writesTheFindingsOfTheLatestLint() {
        PreviewState state = PreviewState.initial(DOCUMENT).rendered(SHOWN)
            .linted(new ShownFindings(2, FINDINGS));
        JsonNode written = read(state);
        assertEquals(FINDINGS, written.path("lint").path("findings"));
        assertFalse(written.path("linting").asBoolean());
    }

    @Test
    void keepsTheEarlierFindingsWhenALintFails() {
        PreviewState state = PreviewState.initial(DOCUMENT).rendered(SHOWN)
            .linted(new ShownFindings(2, FINDINGS)).rendered(SHOWN).unlinted("no vocabulary");
        JsonNode written = read(state);
        assertEquals("no vocabulary", written.path("lintFailure").asString());
        assertEquals(FINDINGS, written.path("lint").path("findings"));
    }

    @Test
    void endsAnUpdateThatChangedNothingWithoutAFailure() {
        PreviewState state = PreviewState.initial(DOCUMENT).updateStarted().settled();
        assertFalse(state.update().running());
        assertEquals(Optional.empty(), state.update().failure());
    }

    @Test
    void tellsAnOpenPreviewTheRunStopped() {
        JsonNode written = read(PreviewState.initial(DOCUMENT).updateStarted().closed());
        assertTrue(written.path("stopped").asBoolean());
        assertFalse(written.path("updating").asBoolean());
    }

    @Test
    void handsAPreviewOpeningLateTheNewestState() {
        PreviewEvents events = new PreviewEvents(PreviewState.initial(DOCUMENT));
        events.changed(PreviewState::updateStarted);
        try (PreviewSubscription subscription = events.subscribed()) {
            assertTrue(subscription.next(PATIENTLY).orElseThrow().update().running());
        }
    }

    @Test
    void replacesAStateWaitingToBeSentRatherThanQueueingBehindIt() {
        PreviewEvents events = new PreviewEvents(PreviewState.initial(DOCUMENT));
        try (PreviewSubscription subscription = events.subscribed()) {
            events.changed(PreviewState::updateStarted);
            events.changed(state -> state.rendered(SHOWN));
            assertTrue(subscription.next(PATIENTLY).orElseThrow().rendering().isPresent());
            assertEquals(Optional.empty(), subscription.next(BRIEFLY));
        }
    }

    @Test
    void sendsNothingMoreToAPreviewThatClosedItsSubscription() {
        PreviewEvents events = new PreviewEvents(PreviewState.initial(DOCUMENT));
        PreviewSubscription subscription = events.subscribed();
        try (subscription) {
            subscription.next(BRIEFLY);
        }
        events.changed(PreviewState::updateStarted);
        assertEquals(Optional.empty(), subscription.next(BRIEFLY));
    }

    @Test
    void stopsWaitingForTheNextStateWhenInterrupted() {
        PreviewEvents events = new PreviewEvents(PreviewState.initial(DOCUMENT));
        try (PreviewSubscription subscription = events.subscribed()) {
            subscription.next(BRIEFLY);
            Thread.currentThread().interrupt();
            assertEquals(Optional.empty(), subscription.next(PATIENTLY));
            assertTrue(Thread.interrupted());
        }
    }

    private static JsonNode read(PreviewState state) {
        return JsonMapper.shared().readTree(state.json());
    }
}
