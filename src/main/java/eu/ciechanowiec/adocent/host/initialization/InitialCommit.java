package eu.ciechanowiec.adocent.host.initialization;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.GitProgram;
import eu.ciechanowiec.adocent.host.GitReply;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.synchronization.Synchronization;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * The first commit of a repository that has none yet.
 *
 * <p>The commit is made under the identity the person configured for Git, with their signing and their
 * hooks, which is why it is made on the host. An identity Git would only guess at from the name of the
 * machine is refused rather than recorded, because a commit carries its author for good.
 *
 * <p>The message follows the commit rules of the software project guideline: a conventional header
 * whose subject holds 15 to 72 characters and ends without a period, and a body stating why, because
 * the commit touches more than two files.
 *
 * @param repository the repository the commit is made in
 * @param git        the Git that makes it
 */
record InitialCommit(ProjectRepository repository, GitProgram git) {

    static final String SUBJECT = "chore: initialize the adocent documentation project";

    static final String BODY = """
        Record the directory as it stands together with the setup adocent init
        lays down: the Git and editor settings, the writing guideline, and the
        adocent configuration and vocabulary, so the repository starts out
        ready for adocent lint and adocent convert.""";

    private static final String CONFIGURED_IDENTITY = "user.useConfigOnly=true";

    private static final String CONFIGURATION_OPTION = "-c";

    /*
     * Git reads a branch that has no commit yet as a revision that does not resolve, which it reports
     * with the exit code 1, and reports a repository it cannot read with another one.
     */
    boolean awaited() {
        GitReply reply = this.git().answer(
            this.repository().root(), List.of("rev-parse", "--verify", "--quiet", "HEAD^{commit}")
        );
        if (reply.code() > 1) {
            throw new FailedRunException(
                "Git could not read the repository at %s: %s".formatted(this.repository().root(), reply.reason())
            );
        }
        return reply.code() == 1;
    }

    /*
     * Asked before anything is written, so a run that could not commit stops while the directory still
     * holds what it held. The directory is the one the repository will be created in, which may not
     * be a repository yet.
     */
    void identityVerified(Path directory) {
        Stream.of("GIT_AUTHOR_IDENT", "GIT_COMMITTER_IDENT")
            .map(
                variable -> this.git().answer(
                    directory, List.of(CONFIGURATION_OPTION, CONFIGURED_IDENTITY, "var", variable)
                )
            ).filter(reply -> reply.code() != 0)
            .findFirst()
            .ifPresent(
                _ -> {
                    throw new FailedRunException(
                        "Git has no configured identity to make the initial commit under. Run "
                            + "'git config --global user.name \"Your Name\"' and "
                            + "'git config --global user.email you@example.com', then run 'adocent init' again"
                    );
                }
            );
    }

    Synchronization.Commit made() {
        Path root = this.repository().root();
        this.git().required(root, "Staging the files for the initial commit failed", List.of("add", "--all"));
        GitReply committed = this.git().answer(
            root, List.of(CONFIGURATION_OPTION, CONFIGURED_IDENTITY, "commit", "--quiet", "-m", SUBJECT, "-m", BODY)
        );
        if (committed.code() != 0) {
            throw new FailedRunException(
                "The initial commit failed: %s. Run 'adocent init' again once Git can commit".formatted(
                    committed.reason()
                )
            );
        }
        String abbreviated = this.git().required(
            root, "Git could not name the initial commit", List.of("rev-parse", "--short", "HEAD")
        ).output().strip();
        return new Synchronization.Commit(abbreviated, SUBJECT);
    }
}
