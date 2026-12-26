package eu.ciechanowiec.adocent.languagetool;

import java.util.Optional;
import org.languagetool.rules.RuleMatch;

/**
 * A LanguageTool match together with the message it is reported with instead of its own.
 *
 * <p>{@link TechnicalLiterals} reports the spelling objections inside a file name or an identifier
 * once, over the whole name, with the advice to set it in monospace, and leaves every other match
 * with its own message.
 *
 * @param match the match
 * @param said  the message replacing the match's own, if any
 */
record SpelledMatch(RuleMatch match, Optional<String> said) {
}
