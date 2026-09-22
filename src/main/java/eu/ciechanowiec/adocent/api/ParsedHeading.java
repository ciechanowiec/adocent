package eu.ciechanowiec.adocent.api;

import java.util.Optional;

/**
 * A heading owned by the native document tree, before that tree leaves document assembly.
 *
 * @param position      the one-based line in the expanded sources
 * @param rendered      the native inline rendering of its title
 * @param identifier    the native target identifier, including generated identifiers
 * @param appendix      whether the native section has the appendix role
 * @param referenceText the native explicit reftext after inline rendering, when one is declared
 */
public record ParsedHeading(
    int position, String rendered, Optional<String> identifier, boolean appendix, Optional<String> referenceText
) {

    /**
     * Preserves construction of a heading without native target assessment.
     *
     * @param position the expanded source position
     * @param rendered the rendered title
     */
    public ParsedHeading(int position, String rendered) {
        this(position, rendered, Optional.empty(), false, Optional.empty());
    }

    /**
     * Preserves construction without native display-label assessment.
     *
     * @param position   the expanded source position
     * @param rendered   the native title
     * @param identifier the native identifier
     * @param appendix   the native appendix role
     */
    public ParsedHeading(int position, String rendered, Optional<String> identifier, boolean appendix) {
        this(position, rendered, identifier, appendix, Optional.empty());
    }
}
