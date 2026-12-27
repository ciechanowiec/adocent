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
 * wholly added. The files are compared one at a time, so no answer needs telling apart by file.
 *
 * <p>The repository may come from somebody the person does not trust, and a comparison Git makes inside
 * it applies the filters and hooks its configuration names, which can be any program. Git is therefore
 * only asked for the committed bytes there, which starts nothing, and compares the two files with no
 * repository at all, even where one encloses the temporary directory or the environment names one.
 *
 * @param root the project repository root as this side sees it
 * @param git  the Git asked about the repository, which is asked as a document run asks it
 */
record CommittedChanges(Path root, GitProgram git) {

    private static final Pattern HUNK = Pattern.compile(
        "^@@ -\\d+(?:,(\\d+))? \\+(\\d+)(?:,(\\d+))? @@.*$", Pattern.MULTILINE
    );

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
        return paths.stream().distinct().flatMap(path -> this.compared(path).stream()).toList();
    }

    /*
     * The leading period makes Git read the path from the project root, which can lie below the top of the
     * repository.
     */
    private List<SourceChange> compared(String path) {
        try {
            GitReply committed = this.git().answer(this.root(), List.of("cat-file", "blob", "HEAD:./" + path));
            return committed.code() == 0 ? this.differences(path, committed.output()) : this.added(path);
        } catch (FailedRunException | UncheckedIOException _) {
            return List.of();
        }
    }

    private List<SourceChange> differences(String path, String committed) {
        try {
            return hunks(path, this.differenceFrom(committed, this.root().resolve(path)));
        } catch (IOException exception) {
            throw new UncheckedIOException("Comparing %s with the last commit failed".formatted(path), exception);
        }
    }

    private String differenceFrom(String committed, Path current) throws IOException {
        Path directory = Files.createTempDirectory("adocent-changes-");
        Path earlier = directory.resolve("committed");
        try {
            Files.writeString(earlier, committed);
            return this.difference(directory, earlier, current);
        } finally {
            Files.deleteIfExists(earlier);
            Files.delete(directory);
        }
    }

    /*
     * Git stores a line break as a line feed however the file writes it, so a carriage return before one
     * is no change. The exit code 1 says that the files differ.
     */
    private String difference(Path directory, Path earlier, Path current) {
        GitReply reply = this.git().answer(
            directory,
            List.of(
                "--git-dir=/dev/null", "diff", "--no-index", "--no-color", "--no-ext-diff", "--no-textconv",
                "--ignore-cr-at-eol",
                "--unified=0", "--", earlier.toString(), current.toString()
            )
        );
        if (reply.code() > 1) {
            throw new FailedRunException("Git could not compare %s: %s".formatted(current, reply.reason()));
        }
        return reply.output();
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
