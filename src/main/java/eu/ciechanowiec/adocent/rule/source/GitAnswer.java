package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.Finding;
import java.util.List;
import java.util.Optional;

/**
 * What version control says about one document and the archived sources it cites.
 *
 * <p>The two rules about pinning differ only in what state the document itself is in, so the state
 * and the sources left unpinned are read once and each rule keeps the findings that belong to its
 * state. A document without archived entries needs no Git pinning assessment.
 *
 * @param mode     the state of the document
 * @param commit   the fixed commit assessed, absent when no snapshot was available or needed
 * @param unpinned the archived sources version control leaves unpinned, each placed at the field
 *                 naming the archived copy
 */
record GitAnswer(GitMode mode, Optional<String> commit, List<Finding> unpinned) {

    GitAnswer {
        unpinned = List.copyOf(unpinned);
    }

    /**
     * Asks version control about a document and its sources.
     *
     * @param reading the document and the project its sources are archived in
     * @return what version control says
     */
    static GitAnswer of(SourceReading reading) {
        if (reading.archived().isEmpty()) {
            return new GitAnswer(GitMode.NONE, Optional.empty(), List.of());
        }
        GitState git = new GitState(reading.repository());
        return new GitAnswer(git.of(reading.document()), git.commit(), new PinnedSources(reading, git).findings());
    }

    /**
     * Gives the findings a rule about one state reports.
     *
     * @param reported the state the rule reports about
     * @return the unpinned sources when the document is in that state, and nothing otherwise
     */
    List<Finding> reported(GitMode reported) {
        return this.mode() == reported ? this.unpinned() : List.of();
    }
}
