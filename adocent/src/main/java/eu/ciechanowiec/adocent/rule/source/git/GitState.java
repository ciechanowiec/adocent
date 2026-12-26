package eu.ciechanowiec.adocent.rule.source.git;

import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.host.ExternalAnswer;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.GitProgram;
import eu.ciechanowiec.adocent.host.GitTranscript;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Evidence from one resolved commit and the relevant paths of a project.
 *
 * <p>Index differences identify staged changes. Raw blob comparisons also detect worktree changes
 * hidden by stat caches, index flags or clean filters. No status query establishes byte equality.
 * Every path query is literal and batched. An unborn branch has no committed bytes. A failed Git
 * command is an operational failure, never evidence of successful pinning.
 */
public final class GitState {

    private static final int GROUP = 512;

    private static final int OBJECT_AT = 2;

    private static final Pattern SPACE = Pattern.compile(" ");

    private static final Pattern RECORD = Pattern.compile("\0");

    private static final String FAILURE = "Git committed-source evidence could not be read";

    private static final GitProgram GIT = GitProgram.inherited().documentary();

    private static final List<String> OPTIONS = List.of("--no-replace-objects", "--literal-pathspecs");

    private final ProjectRepository repository;

    private final Optional<String> commit;

    /**
     * Reads the commit the project repository has checked out.
     *
     * @param repository the project repository
     */
    public GitState(ProjectRepository repository) {
        this.repository = repository;
        this.commit = this.resolved();
    }

    Optional<String> commit() {
        return this.commit;
    }

    GitMode of(Document document) {
        List<String> paths = Stream.concat(Stream.of(document.input()), document.reading().includedFiles().stream())
            .map(path -> path.normalize().toString()).distinct().toList();
        return this.pinned(paths).containsAll(paths) ? GitMode.PINNED : GitMode.DRAFT;
    }

    Set<String> pinned(Collection<String> paths) {
        return this.assessed(paths).entrySet().stream().filter(entry -> entry.getValue().pinned())
            .map(Map.Entry::getKey)
            .collect(Collectors.toUnmodifiableSet());
    }

    Map<String, GitFileState> assessed(Collection<String> paths) {
        return grouped(paths).stream().flatMap(group -> this.assessedGroup(group).entrySet().stream())
            .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    private Map<String, GitFileState> assessedGroup(List<String> paths) {
        if (this.commit.isEmpty()) {
            return Map.of();
        }
        String snapshot = this.commit.orElseThrow();
        Map<String, String> blobs = records(this.text(asked(List.of("ls-tree", "-r", "-z", snapshot, "--"), paths)))
            .map(entry -> entry.split("\t", 2))
            .filter(parts -> parts[0].startsWith("100"))
            .collect(
                Collectors.toUnmodifiableMap(
                    parts -> parts[1], parts -> SPACE.splitAsStream(parts[0]).toList().get(OBJECT_AT)
                )
            );
        Set<String> staged = records(
            this.text(
                asked(
                    List.of(
                        "diff", "--cached", "--relative", "--no-ext-diff", "--no-renames", "--name-only", "-z",
                        snapshot, "--"
                    ), paths
                )
            )
        ).collect(Collectors.toUnmodifiableSet());
        return this.compared(blobs).entrySet().stream().collect(
            Collectors.toUnmodifiableMap(
                Map.Entry::getKey, entry -> new GitFileState(entry.getValue(), staged.contains(entry.getKey()))
            )
        );
    }

    private Map<String, GitBytes> compared(Map<String, String> blobs) {
        if (blobs.isEmpty()) {
            return Map.of();
        }
        byte[] output = this.answer(List.of("cat-file", "--batch"), String.join("\n", blobs.values()) + "\n")
            .required();
        try {
            return new GitBlobs(output).compared(this.repository, blobs);
        } catch (IOException exception) {
            throw new FailedRunException(FAILURE + ": " + exception, exception);
        }
    }

    private Optional<String> resolved() {
        Reply head = this.answer(List.of("rev-parse", "--verify", "--quiet", "HEAD^{commit}"), "");
        if (head.code() == 0) {
            return Optional.of(head.text().strip());
        }
        String branch = this.text(List.of("symbolic-ref", "--quiet", "HEAD")).strip();
        Reply reference = this.answer(List.of("show-ref", "--verify", "--quiet", branch), "");
        if (reference.code() == 1) {
            return Optional.empty();
        }
        throw new FailedRunException(FAILURE + ": HEAD does not resolve to a commit");
    }

    private String text(Collection<String> question) {
        return new String(this.answer(question, "").required(), StandardCharsets.UTF_8);
    }

    private Reply answer(Collection<String> question, String input) {
        try {
            GitTranscript transcript = GIT.transcript(OPTIONS, this.repository.root(), List.copyOf(question), input);
            return new Reply(transcript.answer(), new GitDiagnostic(transcript.errors()).text());
        } catch (IOException exception) {
            throw new FailedRunException(FAILURE + ": " + exception, exception);
        }
    }

    private static List<String> asked(Collection<String> question, Collection<String> paths) {
        return Stream.concat(question.stream(), paths.stream()).toList();
    }

    private static List<List<String>> grouped(Collection<String> paths) {
        List<String> all = paths.stream().distinct().toList();
        return IntStream.range(0, (all.size() + GROUP - 1) / GROUP)
            .mapToObj(index -> all.subList(index * GROUP, Math.min(all.size(), (index + 1) * GROUP)))
            .toList();
    }

    private static Stream<String> records(CharSequence output) {
        return RECORD.splitAsStream(output).filter(entry -> !entry.isEmpty());
    }

    private record Reply(ExternalAnswer answer, String diagnostic) {

        private int code() {
            return this.answer().code();
        }

        private byte[] required() {
            if (this.code() != 0) {
                throw new FailedRunException(FAILURE + ": exit " + this.code() + ": " + this.diagnostic());
            }
            return this.answer().bytes();
        }

        private String text() {
            return new String(this.required(), StandardCharsets.UTF_8);
        }
    }
}
