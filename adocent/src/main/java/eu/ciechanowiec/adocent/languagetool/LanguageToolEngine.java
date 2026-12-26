package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.airness.Justification;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.experimental.UtilityClass;
import org.languagetool.JLanguageTool;
import org.languagetool.Languages;
import org.languagetool.rules.Rule;

/**
 * The started LanguageTool engine of one language.
 *
 * <p>Starting an engine reads the rules and the dictionary of a language, which costs a noticeable
 * fraction of a second and a large part of the heap, and the result never differs within a run
 * because the build pins the version. An engine is therefore started at most once per language for
 * the lifetime of the process. Default-off rules are admitted before the explicit normal-runtime
 * pattern boundary is applied. LanguageTool's DEFAULT level and category gates still apply.
 *
 * <p>Configuration may narrow the admitted findings further. Those document-specific settings apply
 * to findings rather than to this shared engine. The fixed pattern exclusions are different: they
 * belong to the product's writing policy and apply before any document is checked.
 *
 * <p>Nothing reconfigures a started engine afterwards. Whether a rule is on for a given document is
 * settled by the configuration, and it is settled on the findings the engine produced rather than
 * by turning rules off in an engine that other documents of the same run also read.
 *
 * <p>The engine kept here reads on the thread of the run alone. The threads that read a document
 * side by side are lent engines of their own by {@link LanguageToolEngines}, started the same way.
 */
@UtilityClass
public final class LanguageToolEngine {

    /*
     * The languages the specification names, which are more specific than the two languages adocent
     * supports: a document is English or Polish, and LanguageTool checks it as en-US or pl-PL.
     */
    private static final AuthoredEnglish ENGLISH = new AuthoredEnglish();

    private static final String POLISH = "pl-PL";

    @SuppressWarnings("AirnessStaticStateIsBounded")
    @Justification("Keyed by the language enum, so bounded by its constants")
    private static final Map<Language, JLanguageTool> STARTED = new ConcurrentHashMap<>();

    /**
     * Gives the engine that checks documents of one language.
     *
     * @param language the language of the documents to check
     * @return the started engine, with the normal-runtime pattern scope applied
     */
    public static JLanguageTool startedFor(Language language) {
        return STARTED.computeIfAbsent(language, LanguageToolEngine::started);
    }

    /**
     * Starts one more engine of a language with the same normal-runtime pattern scope.
     *
     * @param language the language the engine reads
     * @return the started engine
     */
    static JLanguageTool started(Language language) {
        JLanguageTool engine = new JLanguageTool(
            language == Language.ENGLISH ? ENGLISH : Languages.getLanguageForShortCode(POLISH)
        );
        engine.setCleanOverlappingMatches(language != Language.ENGLISH);
        engine.getAllRules().stream()
            .filter(Rule::isDefaultOff)
            .map(Rule::getId)
            .distinct()
            .forEach(engine::enableRule);
        new LanguageToolScope(language).excluded().forEach(engine::disableRule);
        return engine;
    }
}
