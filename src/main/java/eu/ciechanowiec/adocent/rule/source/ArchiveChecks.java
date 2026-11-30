package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * The checks of the source group that read the file an entry points at, without a quote.
 *
 * <p>Each of them reads the archived file itself: whether it is there at all, whether its bytes are
 * the ones the entry records, whether an email entry records the sender and sending time of the
 * message the file holds, and whether a stored message is named after the time it was sent.
 *
 * @param repository the project the archived files are kept in
 * @param evidence   what the archived sources of a document give the checks, gathered once each
 */
record ArchiveChecks(ProjectRepository repository, ProjectEvidence evidence) {

    /**
     * Gives the checks.
     *
     * @return the checks, in no particular order
     */
    List<BuiltInCheck> all() {
        return List.of(
            new DigestMatches(this.evidence()), new EmailArchiveName(this.repository()),
            new EmailFields(this.repository()), new FileExists(this.repository())
        );
    }
}
