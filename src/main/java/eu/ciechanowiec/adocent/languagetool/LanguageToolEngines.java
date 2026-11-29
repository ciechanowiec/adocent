package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.Gathered;
import eu.ciechanowiec.airness.Justification;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ForkJoinPool;
import java.util.function.Function;
import lombok.experimental.UtilityClass;
import org.languagetool.JLanguageTool;

/**
 * The LanguageTool engines a run reads with side by side.
 *
 * <p>An engine reads one sentence at a time and cannot be read with by two threads at once, while a
 * document has as many sentences as it has. The engines are therefore lent out: a thread that asks
 * takes an idle engine or starts one of its own, reads with it, and hands it back for the next
 * thread that asks. Every engine of a language is started the one way, with every rule on, so a
 * sentence is read the same whichever engine read it. How many are lent at once is how many threads
 * read side by side, which is the threads of the pool and the thread that joined them, so a run
 * starts as many engines as it reads with at once and a thread asking beyond that waits for one to
 * be handed back. The lending itself is written once per language in {@link LentEngines}.
 *
 * <p>An engine loads a good part of a language on its first reading rather than when it is started:
 * the spelling dictionary is built from its word list then, and the tagger and the chunker are
 * loaded then. LanguageTool keeps what one engine built for the next, but only once the first has
 * finished building it, and engines started at the same moment by threads reading side by side
 * each build their own. A run therefore warms one engine before it reads side by side, so the
 * engines started after it find the language loaded.
 *
 * <p>The warming is started the moment the language of the document is known, which is before the
 * document is parsed, and it is given a thread of its own. The parse holds one thread for as long
 * as it takes and leaves every other idle, which is the time the warming takes when nothing else
 * runs. The thread is one the pool the rules read on does not own, because a task handed to that
 * pool waits behind the rules already reading on it, and the warming would then end after the rules
 * it was meant to run ahead of. A reading waits for the warming before it reads side by side, and
 * a reading nothing warmed ahead of warms an engine then, so what it reads with is the same either
 * way. A language is warmed once for the lifetime of the process, because what the warming loads
 * stays loaded.
 *
 * <p>The engine that answers about the rules of a language, and that reads a claim on the thread of
 * the run, is the one {@link LanguageToolEngine} keeps, and it is never lent out here, so nothing
 * reads with it while a thread of its own reads with it too. The warming starts it as well, so the
 * rules of the language are read while the document is parsed rather than after.
 */
@UtilityClass
public final class LanguageToolEngines {

    @SuppressWarnings("AirnessStaticStateIsBounded")
    @Justification("Keyed by the language enum, so bounded by its constants")
    private static final Map<Language, LentEngines> LENDING = new ConcurrentHashMap<>();

    /*
     * The threads of the pool, and the one more thread that joined them and reads beside them.
     */
    private static final int LENT_AT_ONCE = ForkJoinPool.getCommonPoolParallelism() + 1;

    @SuppressWarnings("AirnessStaticStateIsBounded")
    @Justification("Keyed by the language enum, so bounded by its constants")
    private static final Map<Language, Gathered<Language>> WARMING = new ConcurrentHashMap<>();

    private static final String UNWARMED = "LanguageTool could not be warmed";

    private static final String FIRST_SENTENCE = "The engine reads this sentence first.";

    /**
     * Reads with an engine of one language, lent for the length of the reading.
     *
     * @param <T>      what the reading answers with
     * @param language the language the engine reads
     * @param reading  what is read with the engine
     * @return what the reading answered with
     */
    public static <T> T with(Language language, Function<? super JLanguageTool, T> reading) {
        return lending(language).withAny(reading);
    }

    /**
     * Reads with an engine of one language that accepts the spellings a document accepts and no
     * other, lent for the length of the reading.
     *
     * @param <T>     what the reading answers with
     * @param ignored the spellings the document accepts, in the language the engine reads
     * @param reading what is read with the engine
     * @return what the reading answered with
     * @throws FailedRunException when the thread is interrupted while it waits for an engine
     */
    public static <T> T with(IgnoredSpellings ignored, Function<? super JLanguageTool, T> reading) {
        return lending(ignored.language()).with(ignored, reading);
    }

    /**
     * Reads with an engine of one language once its engines are warmed, warming them first when
     * nothing warmed them ahead, so that threads reading side by side with a language no run warmed
     * load it once rather than each on its own.
     *
     * @param <T>      what the reading answers with
     * @param language the language the engine reads
     * @param reading  what is read with the engine
     * @return what the reading answered with
     * @throws FailedRunException when the engine cannot read the sentence it is warmed with
     */
    public static <T> T warmedWith(Language language, Function<? super JLanguageTool, T> reading) {
        warming(language).joined();
        return with(language, reading);
    }

    /**
     * Starts warming the engines of one language on a thread of its own, unless the language is
     * being or has been warmed.
     *
     * @param language the language the engines read
     */
    public static void warmingAhead(Language language) {
        warming(language);
    }

    /**
     * Waits for the engines of one language to be warmed, warming them first when nothing warmed
     * them ahead, and lends the warmed engine once, told the spellings a document accepts.
     *
     * @param ignored the spellings the document accepts, in the language the engine reads
     * @return the engine that was warmed, told those spellings, which is the one lent next
     * @throws FailedRunException when the engine cannot read the sentence it is warmed with
     */
    public static JLanguageTool warmed(IgnoredSpellings ignored) {
        warming(ignored.language()).joined();
        return with(ignored, engine -> engine);
    }

    private static LentEngines lending(Language language) {
        return LENDING.computeIfAbsent(language, started -> new LentEngines(started, LENT_AT_ONCE));
    }

    private static Gathered<Language> warming(Language language) {
        return WARMING.computeIfAbsent(language, started -> Gathered.started(() -> warm(started), UNWARMED));
    }

    /*
     * The kept engine reads first, so that the lent engine finds what the reading builds already
     * built, and the lent engine is left idle for the reading that waits for it. The warming answers
     * with the language it warmed, since a gathered reading answers with something and the engines
     * it built stay where they are.
     */
    private static Language warm(Language language) {
        read(LanguageToolEngine.startedFor(language));
        with(language, LanguageToolEngines::read);
        return language;
    }

    private static JLanguageTool read(JLanguageTool engine) {
        try {
            engine.check(FIRST_SENTENCE);
        } catch (IOException exception) {
            throw new FailedRunException("LanguageTool cannot read the sentence it is warmed with", exception);
        }
        return engine;
    }
}
