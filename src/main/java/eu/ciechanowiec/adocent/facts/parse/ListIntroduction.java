package eu.ciechanowiec.adocent.facts.parse;

import eu.ciechanowiec.adocent.facts.Paragraph;
import java.util.Optional;

/**
 * The native wording introducing a list and its placement relative to that list.
 *
 * @param paragraph         the preceding paragraph or parent item wording
 * @param afterContinuation whether an attached prose paragraph directly precedes a child group
 * @param adjacent          whether no intervening block separates the wording from the group
 */
public record ListIntroduction(Optional<Paragraph> paragraph, boolean afterContinuation, boolean adjacent) {
}
