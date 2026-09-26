package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.Semaphore;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.languagetool.JLanguageTool;
import org.languagetool.rules.spelling.SpellingCheckRule;

/**
 * The engines of one language a run lends out, and how many it lends at once.
 *
 * <p>An engine is started only when none is idle, and a thread that asks while every started one
 * is lent waits for one to be handed back rather than starting another. Two readings draw on the
 * same engines, the one tagging the wording of the document and the one checking it, and the
 * threads of the pool read both side by side, so without the wait each thread that found the idle
 * ones taken at the moment it asked would start an engine of its own, and a run would hold about
 * twice the engines it reads with at once. Starting an engine costs about a second, so that is the
 * cost the wait saves. No thread lends an engine while it holds one, so every thread that holds one
 * hands it back without waiting on another, and the wait always ends.
 *
 * <p>An engine reads for a document knowing the spellings that document accepts, because the
 * spelling rule writes out its suggestions for every word it does not know before the run decides
 * whether the word was accepted, and writing out suggestions is the greater part of what checking a
 * sentence costs. An engine, once told a word, cannot be untold it. An engine told a subset of the
 * words a reading accepts is therefore told the rest and lent, and an engine told a word the reading
 * does not accept is not lent to that reading but let go, so that no reading reads with an engine
 * that accepts a word the document does not. A run reads one document, so it lets go of nothing, and
 * a process reading many documents, as the tests do, lets go of an engine where two documents
 * accept different words, and starts one in its place.
 *
 * <p>The engine handed back last is lent next, because what it read with is still the warmest in
 * memory.
 */
final class LentEngines {

    private static final String INTERRUPTED = "The run was interrupted while it waited for a LanguageTool engine";

    private final Language language;

    private final Semaphore permits;

    private final Deque<LentEngine> idle;

    /**
     * Prepares to lend the engines of one language.
     *
     * @param language   the language the engines read
     * @param lentAtOnce how many engines are lent at once, which is how many are started at most
     */
    LentEngines(Language language, int lentAtOnce) {
        this.language = language;
        this.permits = new Semaphore(lentAtOnce);
        this.idle = new ConcurrentLinkedDeque<>();
    }

    /**
     * Reads with any engine, lent for the length of the reading.
     *
     * @param <T>     what the reading answers with
     * @param reading what is read with the engine
     * @return what the reading answered with
     * @throws FailedRunException when the thread is interrupted while it waits for an engine
     */
    <T> T withAny(Function<? super JLanguageTool, T> reading) {
        return this.lending(() -> Optional.ofNullable(this.idle.pollFirst()).orElseGet(this::started), reading);
    }

    /**
     * Reads with an engine that accepts the spellings a document accepts and no other, lent for the
     * length of the reading.
     *
     * @param <T>     what the reading answers with
     * @param ignored the spellings the document accepts
     * @param reading what is read with the engine
     * @return what the reading answered with
     * @throws FailedRunException when the thread is interrupted while it waits for an engine
     */
    <T> T with(IgnoredSpellings ignored, Function<? super JLanguageTool, T> reading) {
        return this.lending(() -> this.taken(ignored).told(ignored), reading);
    }

    /*
     * The idle engines are taken one by one until one is found that was told no word the reading
     * does not accept, and the ones taken before it are let go.
     */
    private LentEngine taken(IgnoredSpellings ignored) {
        return Stream.generate(() -> Optional.ofNullable(this.idle.pollFirst()))
            .takeWhile(Optional::isPresent)
            .map(Optional::orElseThrow)
            .filter(engine -> ignored.covers(engine.ignored()))
            .findFirst()
            .orElseGet(this::started);
    }

    private <T> T lending(Supplier<LentEngine> taken, Function<? super JLanguageTool, T> reading) {
        acquired(this.permits);
        try {
            return this.read(taken.get(), reading);
        } finally {
            this.permits.release();
        }
    }

    private <T> T read(LentEngine lent, Function<? super JLanguageTool, T> reading) {
        try {
            return reading.apply(lent.engine());
        } finally {
            this.idle.addFirst(lent);
        }
    }

    private LentEngine started() {
        return new LentEngine(LanguageToolEngine.started(this.language), IgnoredSpellings.none(this.language));
    }

    private static void acquired(Semaphore permits) {
        try {
            permits.acquire();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new FailedRunException(INTERRUPTED, exception);
        }
    }

    /*
     * One started engine and the spellings it was told. Telling it more is written as a new value
     * over the same engine, whose own set of words is what grows.
     */
    private record LentEngine(JLanguageTool engine, IgnoredSpellings ignored) {

        LentEngine told(IgnoredSpellings wanted) {
            List<String> beyond = List.copyOf(wanted.beyond(this.ignored()));
            if (beyond.isEmpty()) {
                return this;
            }
            this.engine().getAllRules().stream()
                .filter(SpellingCheckRule.class::isInstance)
                .map(SpellingCheckRule.class::cast)
                .forEach(rule -> rule.addIgnoreTokens(beyond));
            return new LentEngine(this.engine(), wanted);
        }
    }
}
