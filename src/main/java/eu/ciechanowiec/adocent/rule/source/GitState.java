package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * What version control says about the files of one project.
 *
 * <p>Every question is asked of the project root and narrowed to one path, so that the files other
 * tools leave beside a document never reach the answer. A question version control cannot answer -
 * because it is not installed, because the project is not a repository, or because the path it was
 * asked about is not one it tracks - comes back unanswered rather than as a failure, and the rules
 * that ask read an unanswered question as the state it stands for.
 *
 * @param repository the project to ask about
 */
record GitState(ProjectRepository repository) {

    private static final String GIT = "git";

    private static final String AT = "-C";

    private static final String PATHS = "--";

    private static final String INSIDE = "rev-parse";

    private static final String WORK_TREE = "--is-inside-work-tree";

    private static final String LISTED = "ls-files";

    private static final String EXACTLY = "--error-unmatch";

    private static final String STATE = "status";

    private static final String BRIEF = "--porcelain";

    /**
     * Says what version control makes of the document being checked.
     *
     * @param input the input file of the document, relative to the project root
     * @return the state that settles which of the two rules about pinning reports
     */
    GitMode of(Path input) {
        if (this.said(INSIDE, WORK_TREE).isEmpty()) {
            return GitMode.NONE;
        }
        return this.tracked(input) && this.clean(input) ? GitMode.PINNED : GitMode.DRAFT;
    }

    /**
     * Says whether version control tracks a path.
     *
     * @param path the path to ask about, relative to the project root
     * @return whether the path is one the repository holds
     */
    boolean tracked(Path path) {
        return this.said(LISTED, EXACTLY, PATHS, path.toString()).isPresent();
    }

    /**
     * Says whether a path carries nothing version control has yet to record.
     *
     * @param path the path to ask about, relative to the project root
     * @return whether the repository reports nothing at all about that path
     */
    boolean clean(Path path) {
        return this.said(STATE, BRIEF, PATHS, path.toString()).filter(String::isBlank).isPresent();
    }

    private Optional<String> said(String... question) {
        List<String> call = Stream.concat(
            Stream.of(GIT, AT, this.repository().root().toString()), Stream.of(question)
        ).toList();
        return new ToolRun(call).said();
    }
}
