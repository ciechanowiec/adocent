package eu.ciechanowiec.adocent.document.inline;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import java.util.Set;

/**
 * The expanded sources as a sweep for inline markup reads them.
 *
 * <p>Inline markup is not a node of the parsed tree, so an anchor and a cross reference are found in
 * the retained sources instead. Sweeping the sources rather than the converted output is
 * what lets each of them be reported at the exact column it was written at, and skipping the verbatim
 * lines is what keeps markup shown as an example from being read as markup of the document.
 *
 * @param source  the expanded sources to sweep
 * @param skipped the lines to leave out of the sweep
 */
public record SourceScan(DocumentSource source, Set<Integer> skipped) {

    /**
     * Copies the skipped lines so that the sweep covers what it was asked to cover.
     */
    public SourceScan {
        skipped = Set.copyOf(skipped);
    }

    @Override
    public Set<Integer> skipped() {
        return Set.copyOf(this.skipped);
    }
}
