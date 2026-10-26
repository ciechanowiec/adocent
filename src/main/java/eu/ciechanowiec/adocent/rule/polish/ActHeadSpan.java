package eu.ciechanowiec.adocent.rule.polish;

import java.util.regex.MatchResult;

/**
 * A title head and its original wording positions.
 *
 * @param head  the catalogued form
 * @param first the first word, whose case the title policy governs
 * @param end   the exclusive end of a possibly multiword form
 */
record ActHeadSpan(ActHead head, MatchResult first, int end) {
}
