package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.rule.citation.CitedFootnote;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Prepared citation bodies available to DOCX footnote reuses.
 *
 * @param bodies the prepared body keyed by the footnote identifier
 */
record InlinedFootnotes(Map<String, String> bodies) {

    InlinedFootnotes {
        bodies = Map.copyOf(bodies);
    }

    @Override
    public Map<String, String> bodies() {
        return Map.copyOf(this.bodies);
    }

    /**
     * Retains the prepared body of each named citation, preserving the existing last-definition rule.
     *
     * @param citations the original citation occurrences and their derived export bodies
     * @return the bodies available for reuse
     */
    static InlinedFootnotes of(Map<CitedFootnote, String> citations) {
        return new InlinedFootnotes(
            citations.entrySet().stream().sorted(
                Map.Entry.comparingByKey(
                    Comparator.comparingInt(CitedFootnote::start)
                )
            )
                .filter(entry -> !entry.getKey().identifier().isEmpty())
                .collect(
                    Collectors.toUnmodifiableMap(
                        entry -> entry.getKey().identifier(), Map.Entry::getValue, (_, later) -> later
                    )
                )
        );
    }

    /**
     * Expands a known citation reuse into an anonymous footnote.
     *
     * @param identifier the footnote name
     * @param body       the body of the occurrence being exported
     * @return the replacement macro, absent for definitions and unresolved or ordinary reuses
     */
    Optional<String> at(String identifier, String body) {
        return Optional.of(body).filter(String::isBlank)
            .flatMap(_ -> Optional.ofNullable(this.bodies().get(identifier)))
            .map(copied -> "footnote:[" + copied + "]");
    }
}
