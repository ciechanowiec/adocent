package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.facts.Sentence;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.util.List;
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
        try {
            return engine.check(new LiteralTokens(shown).shown(engine));
        } catch (IOException exception) {
            throw new FailedRunException(
                "LanguageTool cannot read the sentence at line %d of %s".formatted(
                    sentence.span().startLine(), sentence.span().path()
                ),
                exception
            );
        }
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
        try {
            return spelling.isMisspelled(term);
        } catch (IOException exception) {
            throw new FailedRunException(
                "LanguageTool cannot check the spelling of %s".formatted(term), exception
            );
        }
    }
}
