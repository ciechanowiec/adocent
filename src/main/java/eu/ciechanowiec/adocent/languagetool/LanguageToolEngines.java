package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.api.Language;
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
 * <p>The engine that answers about the rules of a language, and that reads a claim on the thread of
 * the run, is the one {@link LanguageToolEngine} keeps, and it is never lent out here, so nothing
 * reads with it while a thread of its own reads with it too.
 */
public record LanguageToolEngines() {

    private static final Map<Language, Deque<JLanguageTool>> IDLE = new ConcurrentHashMap<>();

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
}
