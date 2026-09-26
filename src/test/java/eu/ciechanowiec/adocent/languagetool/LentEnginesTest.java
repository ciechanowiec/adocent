package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.languagetool.JLanguageTool;

/**
 * An engine lent out is lent again once handed back, a thread asking while one is lent is lent
 * another, a thread asking while every engine is lent waits for one to be handed back, a thread
 * interrupted while it waits stops the run, an engine told fewer words than a reading accepts is
 * told the rest and lent, and an engine told a word a reading does not accept is not lent to it.
 */
class LentEnginesTest {

    private static final int TWO_AT_ONCE = 2;

    private static final Duration PATIENCE = Duration.ofSeconds(30);

    private static final String ACCEPTED = "Zzzxqq";

    @ParameterizedTest
    @EnumSource(Language.class)
    void lendsTheSameEngineAgainOnceItIsHandedBack(Language language) {
        LentEngines engines = new LentEngines(language, TWO_AT_ONCE);
        assertSame(engines.withAny(engine -> engine), engines.withAny(engine -> engine));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void lendsAnotherEngineWhileOneIsLent(Language language) {
        LentEngines engines = new LentEngines(language, TWO_AT_ONCE);
        List<JLanguageTool> both = engines.withAny(outer -> engines.withAny(inner -> List.of(outer, inner)));
        assertNotSame(both.getFirst(), both.getLast());
    }

    @Test
    @SneakyThrows
    void waitsForAnEngineOnceEveryOneIsLent() {
        LentEngines engines = new LentEngines(Language.ENGLISH, TWO_AT_ONCE);
        CompletableFuture<JLanguageTool> third = new CompletableFuture<>();
        List<JLanguageTool> both = engines.withAny(
            outer -> engines.withAny(inner -> waitedFor(engines, third, List.of(outer, inner)))
        );
        assertTrue(both.contains(third.get(PATIENCE.toSeconds(), TimeUnit.SECONDS)));
    }

    /*
     * The third request is made on a thread of its own while two engines are lent, and it is watched
     * until it waits, which is what proves it was lent nothing before an engine was handed back.
     */
    private static List<JLanguageTool> waitedFor(
        LentEngines engines, CompletableFuture<JLanguageTool> third, List<JLanguageTool> lent
    ) {
        Thread asking = Thread.ofPlatform().start(() -> third.complete(engines.withAny(engine -> engine)));
        Instant deadline = Instant.now().plus(PATIENCE);
        while (asking.getState() != Thread.State.WAITING && Instant.now().isBefore(deadline)) {
            Thread.onSpinWait();
        }
        assertSame(Thread.State.WAITING, asking.getState());
        return lent;
    }

    @Test
    void stopsTheRunWhenInterruptedWhileWaiting() {
        LentEngines engines = new LentEngines(Language.ENGLISH, TWO_AT_ONCE);
        Thread.currentThread().interrupt();
        assertThrows(FailedRunException.class, () -> engines.withAny(engine -> engine));
        assertTrue(Thread.interrupted());
    }

    @Test
    void widensAnEngineToldFewerWords() {
        LentEngines engines = new LentEngines(Language.ENGLISH, TWO_AT_ONCE);
        IgnoredSpellings accepted = new IgnoredSpellings(Language.ENGLISH, Set.of(ACCEPTED));
        JLanguageTool untold = engines.with(IgnoredSpellings.none(Language.ENGLISH), engine -> engine);
        assertSame(untold, engines.with(accepted, engine -> engine));
    }

    @Test
    void lendsNoEngineToldAWordTheReadingDoesNotAccept() {
        LentEngines engines = new LentEngines(Language.ENGLISH, TWO_AT_ONCE);
        IgnoredSpellings accepted = new IgnoredSpellings(Language.ENGLISH, Set.of(ACCEPTED));
        JLanguageTool told = engines.with(accepted, engine -> engine);
        assertNotSame(told, engines.with(IgnoredSpellings.none(Language.ENGLISH), engine -> engine));
    }
}
