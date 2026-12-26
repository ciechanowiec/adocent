package eu.ciechanowiec.adocent.worker;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.GitProgram;
import eu.ciechanowiec.adocent.host.GitReply;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;

/**
 * How the source files of a rendering differ from the last commit of the project repository.
 *
 * <p>Git compares each file as it stands now with the commit the repository is on. A file the commit
 * doesn't hold, because Git doesn't track it yet or because the repository has no commit at all, is
 * wholly added. Every path is passed to Git literally, one file to a call, so no path is read as a
 * pattern and no answer needs telling apart by file.
 *
 * @param root the project repository root as this side sees it
 * @param git  the Git asked about the repository, which is asked as a document run asks it
 */
record CommittedChanges(Path root, GitProgram git) {

    private static final Pattern HUNK = Pattern.compile(
        "^@@ -\\d+(?:,(\\d+))? \\+(\\d+)(?:,(\\d+))? @@.*$", Pattern.MULTILINE
    );

    private static final String LITERAL = "--literal-pathspecs";

    CommittedChanges {
        git = git.documentary();
    }

    /**
     * Compares each file with the last commit.
     *
     * <p>The comparison serves the reader of a preview and never decides one, so a file Git can't
     * compare is left without changes rather than stopping the rendering it belongs to.
     *
     * @param paths the files, relative to the project repository root
     * @return every run of lines that differs, file by file in the order given
     */
    List<SourceChange> of(Collection<String> paths) {
        try {
            boolean committed = this.git().answer(
                this.root(), List.of("rev-parse", "--verify", "--quiet", "HEAD^{commit}")
            ).code() == 0;
            return paths.stream().distinct().flatMap(path -> this.compared(path, committed).stream()).toList();
        } catch (FailedRunException _) {
            return List.of();
        }
    }

    private List<SourceChange> compared(String path, boolean committed) {
        try {
            return committed && this.tracked(path) ? this.differences(path) : this.added(path);
        } catch (FailedRunException | UncheckedIOException _) {
            return List.of();
        }
    }

    private boolean tracked(String path) {
        return !this.git().required(
            this.root(), "Git could not tell whether it tracks %s".formatted(path),
            List.of(LITERAL, "ls-files", "-z", "--", path)
        ).output().isEmpty();
    }

    private List<SourceChange> differences(String path) {
        GitReply reply = this.git().required(
            this.root(), "Git could not compare %s with the last commit".formatted(path),
            List.of(
                LITERAL, "diff", "--no-color", "--no-ext-diff", "--no-textconv", "--no-renames", "--unified=0",
                "HEAD", "--", path
            )
        );
        return hunks(path, reply.output());
    }

    /*
     * Git opens each run with a header counting its lines on both sides, where a count left out is
     * one, and follows it with the lines it removed and then the lines it added. The file header comes
     * before the first run, and a note that a side ends without a line break starts with a backslash.
     */
    static List<SourceChange> hunks(String path, String diff) {
        List<MatchResult> headers = HUNK.matcher(diff).results().toList();
        return IntStream.range(0, headers.size()).mapToObj(index -> hunk(path, diff, headers, index)).toList();
    }

    private static SourceChange hunk(String path, String diff, List<MatchResult> headers, int index) {
        MatchResult header = headers.get(index);
        int end = index + 1 < headers.size() ? headers.get(index + 1).start() : diff.length();
        List<String> body = diff.substring(header.end(), end).lines().toList();
        return new SourceChange(
            path, Integer.parseInt(header.group(2)), counted(header.group(3)), counted(header.group(1)),
            side(body, "-"), side(body, "+")
        );
    }

    private static List<String> side(List<String> body, String sign) {
        return body.stream().filter(line -> line.startsWith(sign)).map(line -> line.substring(1)).toList();
    }

    private static int counted(@Nullable String count) {
        return Optional.ofNullable(count).map(Integer::parseInt).orElse(1);
    }

    private List<SourceChange> added(String path) {
        try {
            List<String> lines = Files.readString(this.root().resolve(path)).lines().toList();
            return lines.isEmpty()
                ? List.of()
                : List.of(new SourceChange(path, 1, lines.size(), 0, List.of(), lines));
        } catch (IOException exception) {
            throw new UncheckedIOException("Reading %s failed".formatted(path), exception);
        }
    }
}
