package eu.ciechanowiec.adocent.languagetool;

import java.util.Set;
import lombok.experimental.UtilityClass;
import org.languagetool.rules.RuleMatch;

/**
 * The one name a reference to a section is read as.
 *
 * <p>A heading is a title rather than a phrase of the sentence that refers to it, so a reference to
 * a section showing no words of its own is read as this one name instead of the heading's words. The
 * name is a word no dictionary holds, so the engine reads it as the proper name a quoted title
 * stands for, and inflects nothing around it.
 *
 * <p>The name has no sound of its own, so an article written before it is not weighed against it.
 * The article before such a reference is weighed against nothing rather than against a sound the
 * reader never hears.
 */
@UtilityClass
final class SectionName {

    /**
     * The name every reference to a section is read as.
     */
    static final String NAME = "Qref";

    private static final Set<String> SOUNDED = Set.of("EN_A_VS_AN");

    private static final String BEFORE = " ";

    /**
     * Keeps a match unless it weighs an article against the sound of the name.
     *
     * @param shown the sentence as the engine read it
     * @param match the LanguageTool match to judge, located on that reading
     * @return whether the match remains a finding
     */
    static boolean keeps(String shown, RuleMatch match) {
        return !SOUNDED.contains(match.getRule().getId())
            || !shown.startsWith(BEFORE + NAME, Math.min(match.getToPos(), shown.length()));
    }
}
