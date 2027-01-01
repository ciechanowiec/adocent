package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.Set;

/**
 * Upstream patterns whose premises contradict the document's writing requirements.
 *
 * <p>These exclusions apply before matching, including when a configuration admits the registry
 * identifier. A current calendar cannot establish the report's event time. DATE_NEW_YEAR and
 * EN_DATE_WEEKDAY_CURRENTYEAR ask that calendar too: the first takes a correct date of the previous
 * year for a mistake throughout January, and the second reads a date without a year as one of the
 * current year. Singular their and plain source punctuation must not be replaced by the opposite
 * upstream house style. The two English range patterns are named separately because the Polish rule
 * with the same ID has another purpose.
 * APOSTROPHE_S misreads ordinary plurals as possessives and supplies an unfinished message.
 * POSSESSIVE_APOSTROPHE cannot reliably distinguish plural noun modifiers from missing possessives.
 * The second Oxford-clause pattern similarly mistakes a coordinated noun modifier for a clause.
 * The fifth principal pattern reads every plural principal after a preposition or verb of opposition
 * as a misspelled principle, though principals also name the parties of an access check.
 *
 * @param language the language whose concrete patterns are selected
 */
record LanguageToolScope(Language language) {

    private static final Set<String> ENGLISH = Set.of(
        "DATE_FUTURE_VERB_PAST", "DATE_FUTURE_VERB_PAST_US", "DATE_NEW_YEAR", "EN_DATE_WEEKDAY_CURRENTYEAR",
        "AGREEMENT_THEIR_HIS", "DASH_RULE[5]", "DASH_RULE[6]", "ABLE_TO_PASSIVE[1]", "TIRED_INTENSIFIERS",
        "EN_REDUNDANCY_REPLACE",
        "IT_IS_OBVIOUS", "IN_ORDER_TO", "APOSTROPHE_S", "POSSESSIVE_APOSTROPHE", "OXFORD_NEW_CLAUSE[2]",
        "IN_PRINCIPAL[5]"
    );

    private static final Set<String> POLISH = Set.of("PL_ELLIPSIS", "PL_WORD_REPEAT");

    /**
     * Gives exact upstream IDs or full pattern IDs outside the normal checking scope.
     *
     * @return the immutable selection boundary for this language
     */
    Set<String> excluded() {
        return this.language() == Language.ENGLISH ? ENGLISH : POLISH;
    }
}
