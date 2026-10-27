package eu.ciechanowiec.adocent.notation;

import java.util.List;
import java.util.regex.MatchResult;
import java.util.stream.Stream;

/**
 * Complete journal spans shared by source-aware wording and quantity checks.
 *
 * @param text the original wording to recognize without rewriting its identifiers
 */
public record JournalReferences(CharSequence text) {

    /**
     * Reads recognizable complete addresses, including notation that needs correction.
     *
     * @return each recognized journal and its source span
     */
    public List<JournalReference> references() {
        return LegalSourceCatalog.journals().stream().flatMap(
            journal -> journal.recognitionPattern().matcher(this.text()).results()
                .map(match -> new JournalReference(journal, match))
        ).toList();
    }

    /**
     * Gives the unchanged identifier spans for masking in quantity comparisons.
     *
     * @return complete recognizable journal matches
     */
    public Stream<MatchResult> matches() {
        return this.references().stream().map(JournalReference::match);
    }

    /**
     * Checks that punctuation belongs to a recognized journal rather than neighboring prose.
     *
     * @param start the opening source offset
     * @param end   the exclusive closing source offset
     * @return whether a complete reference contains the whole range
     */
    public boolean contains(int start, int end) {
        return this.matches().anyMatch(match -> match.start() <= start && end <= match.end());
    }
}
