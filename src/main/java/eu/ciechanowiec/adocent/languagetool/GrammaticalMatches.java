package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.languagetool.english.EnglishMatches;
import eu.ciechanowiec.adocent.languagetool.polish.PolishMatches;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import org.languagetool.rules.RuleMatch;

/**
 * The matches of the upstream grammar rules that every filter of an upstream pattern keeps.
 *
 * <p>Each filter answers for one upstream pattern and reads the match in the coordinates of the
 * sentence the engine analysed, so they all run before a match is carried back onto the author's
 * markup. The filters of one language never keep a match of the other, which leaves their order free.
 */
@UtilityClass
final class GrammaticalMatches {

    /**
     * Keeps the matches of the grammar rules that every filter of an upstream pattern keeps.
     *
     * @param matches  the matches of one sentence, in the upstream sentence coordinates
     * @param standing whether the sentence stands alone, as a heading or a label does
     * @return the matches every filter keeps
     */
    static Stream<RuleMatch> kept(Stream<RuleMatch> matches, boolean standing) {
        return PolishMatches.kept(EnglishMatches.kept(matches, standing));
    }
}
