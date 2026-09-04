package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.api.Language;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.languagetool.JLanguageTool;
import org.languagetool.Languages;
import org.languagetool.rules.Rule;

/**
 * The started LanguageTool engine of one language.
 *
 * <p>Starting an engine reads the rules and the dictionary of a language, which costs a noticeable
 * fraction of a second and a large part of the heap, and the result never differs within a run
 * because the build pins the version. An engine is therefore started at most once per language for
 * the lifetime of the process, and every engine is left in one state: every rule of the language on,
 * including the rules LanguageTool itself ships switched off.
 *
 * <p>That is one rule wider than the set the specification runs, which leaves off a LanguageTool
 * rule a built-in rule contradicts. Such a rule is switched off where every other rule is, on the
 * findings rather than in the engine, because the engine is shared by every document of the run and
 * the configuration that decides the matter belongs to one document.
 *
 * <p>Nothing reconfigures a started engine afterwards. Whether a rule is on for a given document is
 * settled by the configuration, and it is settled on the findings the engine produced rather than
 * by turning rules off in an engine that other documents of the same run also read.
 *
 * <p>The engine kept here reads on the thread of the run alone. The threads that read a document
 * side by side are lent engines of their own by {@link LanguageToolEngines}, started the same way.
 */
public record LanguageToolEngine() {

    /*
     * The language codes the specification names, which are more specific than the two languages
     * adocent supports: a document is English or Polish, and LanguageTool checks it as en-US or
     * pl-PL.
     */
    private static final Map<Language, String> CODES = Map.of(
        Language.ENGLISH, "en-US", Language.POLISH, "pl-PL"
    );

    private static final Map<Language, JLanguageTool> STARTED = new ConcurrentHashMap<>();

    /**
     * Gives the engine that checks documents of one language.
     *
     * @param language the language of the documents to check
     * @return the started engine, with every rule of that language on
     */
    public JLanguageTool startedFor(Language language) {
        return STARTED.computeIfAbsent(language, LanguageToolEngine::started);
    }

    /**
     * Starts one more engine of a language, with every rule of that language on.
     *
     * @param language the language the engine reads
     * @return the started engine
     */
    static JLanguageTool started(Language language) {
        JLanguageTool engine = new JLanguageTool(
            Languages.getLanguageForShortCode(CODES.get(language))
        );
        engine.getAllRules().stream()
            .filter(Rule::isDefaultOff)
            .map(Rule::getId)
            .distinct()
            .forEach(engine::enableRule);
        return engine;
    }
}
