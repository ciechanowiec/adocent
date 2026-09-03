package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * What version control says about the files of one project.
 *
 * <p>Every question is asked of the project root and narrowed to the paths it is about, so that the
 * files other tools leave beside a document never reach the answer. A question version control
 * cannot answer - because it is not installed, because the project is not a repository, or because
 * the path it was asked about is not one it tracks - comes back unanswered rather than as a failure,
 * and the rules that ask read an unanswered question as the state it stands for.
 *
 * <p>A question about many paths is asked in one call rather than once per path, because every call
 * reads the whole index of the repository, and a document cites as many archived sources as it has
 * bibliography entries. The paths are handed over in bounded groups, so that a bibliography of any
 * length stays inside what one command line may carry, and the answers are read record by record
 * off the raw form, in which a path with a space or a character outside ASCII is written as it is
 * rather than quoted.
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

    private static final String RAW = "-z";

    private static final Pattern RECORD = Pattern.compile("\0");

    /*
     * A status record opens with two state letters and a space, and the path follows them.
     */
    private static final int PATH_AT = 3;

    /*
     * The state letters of a record whose path was renamed or copied, in either of the two places
     * a record writes a state.
     */
    private static final Pattern MOVED = Pattern.compile("^(?:[RC].|.[RC])");

    /*
     * How many records a renamed or copied path takes up: its own, and the one naming its origin.
     */
    private static final int WITH_ORIGIN = 2;

    /*
     * How many paths one call is handed. Far below what a command line carries on any platform the
     * runtime image runs on, and far above what a bibliography holds.
     */
    private static final int GROUP = 512;

    /**
     * Says what version control makes of the document being checked.
     *
     * @param input the input file of the document, relative to the project root
     * @return the state that settles which of the two rules about pinning reports
     */
    GitMode of(Path input) {
        if (this.said(List.of(INSIDE, WORK_TREE)).isEmpty()) {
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
        return this.said(List.of(LISTED, EXACTLY, PATHS, path.toString())).isPresent();
    }

    /**
     * Says which of several paths version control tracks.
     *
     * @param paths the paths to ask about, relative to the project root and normalized
     * @return those of them the repository holds, as the repository writes them
     */
    Set<String> tracked(Collection<String> paths) {
        return grouped(paths).stream()
            .flatMap(group -> this.said(asked(List.of(LISTED, RAW, PATHS), group)).stream())
            .flatMap(GitState::records)
            .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Says whether a path carries nothing version control has yet to record.
     *
     * @param path the path to ask about, relative to the project root
     * @return whether the repository reports nothing at all about that path
     */
    boolean clean(Path path) {
        return this.said(List.of(STATE, BRIEF, PATHS, path.toString())).filter(String::isBlank).isPresent();
    }

    /**
     * Says which of several paths carry something version control has yet to record.
     *
     * <p>A group the repository cannot answer about is read as carrying such bytes throughout,
     * because a path the repository is silent about is not one it has shown to be recorded.
     *
     * @param paths the paths to ask about, relative to the project root and normalized
     * @return those of them the repository reports something about
     */
    Set<String> unclean(Collection<String> paths) {
        return grouped(paths).stream()
            .flatMap(
                group -> this.said(asked(List.of(STATE, BRIEF, RAW, PATHS), group))
                    .map(GitState::changed)
                    .orElseGet(group::stream)
            )
            .collect(Collectors.toUnmodifiableSet());
    }

    private Optional<String> said(Collection<String> question) {
        List<String> call = Stream.concat(
            Stream.of(GIT, AT, this.repository().root().toString()), question.stream()
        ).toList();
        return new ToolRun(call).said();
    }

    private static List<String> asked(Collection<String> question, Collection<String> group) {
        return Stream.concat(question.stream(), group.stream()).toList();
    }

    private static List<List<String>> grouped(Collection<String> paths) {
        List<String> all = List.copyOf(paths);
        return IntStream.range(0, (all.size() + GROUP - 1) / GROUP)
            .mapToObj(index -> all.subList(index * GROUP, Math.min(all.size(), (index + 1) * GROUP)))
            .toList();
    }

    private static Stream<String> records(CharSequence said) {
        return RECORD.splitAsStream(said).filter(entry -> !entry.isEmpty());
    }

    /*
     * A record of a renamed or copied path is followed by a record holding the path it was renamed
     * or copied from, which is a path the question was not about and is stepped over.
     */
    private static Stream<String> changed(CharSequence said) {
        List<String> entries = records(said).toList();
        Collection<String> paths = new ArrayList<>();
        int at = 0;
        while (at < entries.size()) {
            String entry = entries.get(at);
            paths.add(entry.substring(Math.min(PATH_AT, entry.length())));
            at += MOVED.matcher(entry).lookingAt() ? WITH_ORIGIN : 1;
        }
        return paths.stream();
    }
}
