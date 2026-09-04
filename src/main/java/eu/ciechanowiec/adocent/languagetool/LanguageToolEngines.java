package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.util.Deque;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.function.Function;
import org.languagetool.JLanguageTool;

/**
 * The LanguageTool engines a run reads with side by side.
 *
 * <p>An engine reads one sentence at a time and cannot be read with by two threads at once, while a
 * document has as many sentences as it has. The engines are therefore lent out: a thread that asks
 * takes an idle engine or starts one of its own, reads with it, and hands it back for the next
 * thread that asks. Every engine of a language is started the one way, with every rule on, so a
 * sentence is read the same whichever engine read it, and an engine is started only when every
 * started one is lent, so a run starts as many as it reads with at once. The engine handed back
 * last is lent next, because what it read with is still the warmest in memory.
 *
 * <p>An engine loads a good part of a language on its first reading rather than when it is started:
 * the spelling dictionary is built from its word list then, and the tagger and the chunker are
 * loaded then. LanguageTool keeps what one engine built for the next, but only once the first has
 * finished building it, and engines started at the same moment by threads reading side by side
 * each build their own. A run therefore warms one engine before it reads side by side, so the
 * engines started after it find the language loaded.
 *
 * <p>The engine that answers about the rules of a language, and that reads a claim on the thread of
 * the run, is the one {@link LanguageToolEngine} keeps, and it is never lent out here, so nothing
 * reads with it while a thread of its own reads with it too.
 */
public record LanguageToolEngines() {

    private static final Map<Language, Deque<JLanguageTool>> IDLE = new ConcurrentHashMap<>();

    private static final String WARMING = "The engine reads this sentence first.";

    /**
     * Reads with an engine of one language, lent for the length of the reading.
     *
     * @param <T>      what the reading answers with
     * @param language the language the engine reads
     * @param reading  what is read with the engine
     * @return what the reading answered with
     */
    public <T> T with(Language language, Function<? super JLanguageTool, T> reading) {
        Deque<JLanguageTool> idle = IDLE.computeIfAbsent(language, _ -> new ConcurrentLinkedDeque<>());
        JLanguageTool engine = Optional.ofNullable(idle.pollFirst())
            .orElseGet(() -> LanguageToolEngine.started(language));
        try {
            return reading.apply(engine);
        } finally {
            idle.addFirst(engine);
        }
    }

    /**
     * Reads one sentence with a lent engine of one language, so that what an engine loads on its
     * first reading is loaded before the run reads side by side.
     *
     * @param language the language the engine reads
     * @return the engine that was warmed, which is the one lent next
     * @throws FailedRunException when the engine cannot read the sentence
     */
    public JLanguageTool warmed(Language language) {
        return this.with(language, LanguageToolEngines::read);
    }

    private static JLanguageTool read(JLanguageTool engine) {
        try {
            engine.check(WARMING);
        } catch (IOException exception) {
            throw new FailedRunException("LanguageTool cannot read the sentence it is warmed with", exception);
        }
        return engine;
    }
}
