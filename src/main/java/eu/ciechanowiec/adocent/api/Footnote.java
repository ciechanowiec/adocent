package eu.ciechanowiec.adocent.api;

import java.util.List;
import java.util.Optional;

/**
 * A footnote written in the sources, and the bibliography entries it cites.
 *
 * <p>A footnote written with an empty pair of brackets reuses a footnote defined earlier, so it
 * carries no body of its own. Every other footnote carries one. The cited entries are the anchor
 * identifiers the body points at, which is what makes a citation footnote tellable from a footnote
 * that only remarks on something.
 *
 * @param id        the identifier the footnote declares or reuses
 * @param body      the wording inside the brackets, absent when the footnote reuses an earlier one
 * @param reuse     whether the footnote reuses a footnote defined earlier
 * @param citations the anchor identifiers of the bibliography entries the body cites, in order
 * @param span      the place in the sources the footnote was written at
 */
public record Footnote(
    String id, Optional<String> body, boolean reuse, List<String> citations, SourceSpan span
) implements DocumentElement {

    /**
     * Copies the citation list so that the footnote stays the footnote it was built as.
     */
    public Footnote {
        citations = List.copyOf(citations);
    }

    @Override
    public List<String> citations() {
        return List.copyOf(this.citations);
    }
}
