package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.facts.Sentence;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.util.List;
import java.util.function.Supplier;
import lombok.experimental.UtilityClass;
import org.languagetool.JLanguageTool;
import org.languagetool.rules.RuleMatch;
import org.languagetool.rules.spelling.SpellingCheckRule;

/**
 * The two questions a check puts to a lent engine that can fail to be answered.
 *
 * <p>An engine reads its dictionaries and rule files as it goes, so either question may fail on a
 * file it cannot read. A failure stops the run and names what the engine was asked about.
 */
@UtilityClass
final class EngineQueries {

    /**
     * Checks one sentence, handed to the engine as {@link LiteralTokens} describes.
     *
     * @param engine   the engine lent for the prose the sentence stands in
     * @param sentence the sentence, which locates a failure
     * @param shown    the text of the sentence the engine is to read
     * @return the matches the engine raised
     * @throws FailedRunException when the engine cannot read the sentence
     */
    static List<RuleMatch> matched(JLanguageTool engine, Sentence sentence, String shown) {
        return answered(() -> engine.check(new LiteralTokens(shown).shown(engine)), () -> unread(sentence));
    }

    /**
     * Asks the spelling rule of the engine about one word.
     *
     * @param spelling the spelling rule of the lent engine
     * @param term     the word as written
     * @return whether the spelling rule rejects the word
     * @throws FailedRunException when the spelling rule cannot read its dictionary
     */
    static boolean misspelled(SpellingCheckRule spelling, String term) {
        return answered(() -> spelling.isMisspelled(term), () -> unchecked(term));
    }

    /**
     * Puts one question to the engine, and stops the run when the engine cannot answer it.
     *
     * @param <T>     the kind of answer
     * @param query   the question
     * @param failure what the run reports when the engine cannot answer
     * @return the answer of the engine
     * @throws FailedRunException when the engine cannot read a file the answer needs
     */
    static <T> T answered(EngineQuery<T> query, Supplier<String> failure) {
        try {
            return query.answer();
        } catch (IOException exception) {
            throw new FailedRunException(failure.get(), exception);
        }
    }

    /**
     * Says which sentence the engine could not read.
     *
     * @param sentence the sentence
     * @return the report of the failure
     */
    static String unread(Sentence sentence) {
        return "LanguageTool cannot read the sentence at line %d of %s".formatted(
            sentence.span().startLine(), sentence.span().path()
        );
    }

    /**
     * Says which word the spelling rule could not check.
     *
     * @param term the word as written
     * @return the report of the failure
     */
    static String unchecked(String term) {
        return "LanguageTool cannot check the spelling of %s".formatted(term);
    }
}
