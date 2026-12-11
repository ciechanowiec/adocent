package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.util.List;

/**
 * The stretches of a document inside which a short form is introduced once.
 *
 * <p>By default each top-level section is one scope, together with its subsections, and the text
 * before the first top-level section is another. A document that introduces each short form once is
 * one scope as a whole.
 *
 * @param boundaries the expanded offsets at which a new scope starts
 */
public record ExpansionScopes(List<Integer> boundaries) {

    /**
     * Keeps the boundaries as an immutable value.
     */
    public ExpansionScopes {
        boundaries = List.copyOf(boundaries);
    }

    /**
     * Divides a document under its expansion setting.
     *
     * @param parsed      the parsed document
     * @param eachSection whether each top-level section is a scope of its own
     * @return the scopes of the document
     */
    public static ExpansionScopes of(ParsedDocument parsed, boolean eachSection) {
        return new ExpansionScopes(eachSection ? new ExpansionSections(parsed).offsets() : List.of());
    }

    /**
     * Gives the offset at which the scope holding an offset starts.
     *
     * @param offset an expanded offset
     * @return the scope's first offset, or zero for the text before the first boundary
     */
    public int start(int offset) {
        return this.boundaries().stream().filter(boundary -> boundary <= offset).mapToInt(Integer::intValue).max()
            .orElse(0);
    }

    /**
     * Says whether two offsets lie in one scope.
     *
     * @param one   an expanded offset
     * @param other another expanded offset
     * @return whether no scope boundary separates them
     */
    public boolean same(int one, int other) {
        return this.start(one) == this.start(other);
    }
}
