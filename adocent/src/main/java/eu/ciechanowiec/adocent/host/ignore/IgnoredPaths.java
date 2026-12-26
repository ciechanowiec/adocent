package eu.ciechanowiec.adocent.host.ignore;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.GitProgram;
import eu.ciechanowiec.adocent.host.GitReply;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.synchronization.StagedWrite;
import eu.ciechanowiec.adocent.host.synchronization.Synchronization;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The guarantee that Git ignores the paths every adocent project ignores.
 *
 * <p>Whether Git ignores a path is Git's to say, so the guarantee is read from Git itself rather than
 * from a reading of the {@code .gitignore} lines here. One call asks about every probe at once and
 * names, for each, the pattern that decided it and the file that pattern stands in. A probe counts as
 * ignored only when that pattern ignores rather than re-includes and stands in a {@code .gitignore} of
 * the working tree. A pattern in {@code .git/info/exclude} or in the excludes file of the account
 * ignores the probe on this clone alone, and every other clone of the repository tracks it.
 *
 * <p>The {@code .gitignore} at the project root is where a missing pattern is added. Git lets the last
 * matching line of a file decide, so a pattern appended to the end of that file overrides any line above
 * it that re-includes the path. It also overrides every {@code .gitignore} of a directory above the
 * project. A {@code .gitignore} further down the tree decides before the project's own does, and nothing
 * appended there reaches past it, so a probe decided below is reported rather than repaired.
 *
 * @param repository the project whose ignore rules are read
 * @param git        the Git that reads them
 */
public record IgnoredPaths(ProjectRepository repository, GitProgram git) {

    /**
     * The name of a file that holds ignore rules, and of the root one in particular.
     */
    static final String FILE = ".gitignore";

    private static final String ADDED = "# Paths every adocent project ignores";

    private static final String BREAK = "\n";

    private static final int FIELDS = 4;

    private static final String GIT_DIRECTORY = ".git";

    private static final String DOCUMENT = "README.adoc";

    /**
     * Stops the run unless Git ignores every path every adocent project ignores.
     *
     * @throws FailedRunException when Git tracks one of those paths, or cannot say whether it does
     */
    public void verified() {
        this.unmet().stream().findFirst().ifPresent(
            unmet -> {
                throw new FailedRunException(
                    ("Git does not ignore %s, which every adocent project ignores with the .gitignore "
                        + "pattern %s. %s").formatted(
                            unmet.pattern().probe(), unmet.pattern().pattern(), this.repository().remedy()
                        )
                );
            }
        );
    }

    /**
     * Settles, before anything is written, that Git can track the documents of the project and that
     * appending to the project's file can make the guarantee hold. A probe decided by a deeper file
     * cannot be reached from the project root, and finding that out after the other project files were
     * written would leave the run half applied for nothing.
     *
     * @throws FailedRunException when a file above the project ignores its documents, or when a deeper
     *                            file keeps Git from ignoring a path of the guarantee
     */
    public void attainable() {
        this.documentsTracked();
        this.unmet().stream().filter(unmet -> unmet.decidedBelowRootOf(this.repository())).findFirst().ifPresent(
            unmet -> {
                throw new FailedRunException(
                    ("The line %s of %s keeps Git from ignoring %s, which every adocent project ignores. "
                        + "Remove the line and run 'adocent init' again").formatted(
                            unmet.line(), unmet.source(), unmet.pattern().probe()
                        )
                );
            }
        );
    }

    /*
     * A project below the top of its Git repository can stand in a directory a file above it ignores.
     * Git would then track none of its documents, and nothing the run writes could change that. The
     * project's own file is left out, because what it ignores is the author's to decide.
     */
    private void documentsTracked() {
        IgnoreDecision decision = this.decisions(List.of(DOCUMENT)).getOrDefault(DOCUMENT, IgnoreDecision.NONE);
        boolean above = !this.repository().top().resolve(decision.source()).startsWith(this.repository().root());
        if (this.ignores(decision) && above) {
            throw new FailedRunException(
                ("The line %s of %s keeps Git from tracking the documents in %s. "
                    + "Remove the line and run 'adocent init' again").formatted(
                        decision.line(), decision.source(), this.repository().root()
                    )
            );
        }
    }

    /**
     * Writes the whole guarantee where the project has no .gitignore, and otherwise appends the
     * patterns of the probes Git does not ignore. A file Git already reads as ignoring every probe is
     * left as it is, whatever its lines are.
     *
     * @param file the .gitignore at the project root
     * @return how the file changed
     */
    public Synchronization.Change ensured(SafePath file) {
        if (!Files.exists(file.value())) {
            byte[] whole = IgnoreGuarantee.carried().written().getBytes(StandardCharsets.UTF_8);
            new StagedWrite(this.repository(), file).written(whole, FILE);
            return Synchronization.Change.CREATED;
        }
        return this.supplemented(file);
    }

    private Synchronization.Change supplemented(SafePath file) {
        List<UnmetPattern> unmet = this.unmet();
        if (!unmet.isEmpty()) {
            new StagedWrite(this.repository(), file).written(appended(file.value(), unmet), FILE);
        }
        return unmet.isEmpty() ? Synchronization.Change.UNCHANGED : Synchronization.Change.UPDATED;
    }

    private static byte[] appended(Path path, List<UnmetPattern> unmet) {
        byte[] existing = read(path);
        String separator = separator(existing);
        String block = Stream.concat(Stream.of(ADDED), unmet.stream().map(entry -> entry.pattern().pattern()))
            .collect(Collectors.joining(BREAK, separator, BREAK));
        byte[] added = block.getBytes(StandardCharsets.UTF_8);
        byte[] whole = Arrays.copyOf(existing, existing.length + added.length);
        System.arraycopy(added, 0, whole, existing.length, added.length);
        return whole;
    }

    private static String separator(byte[] existing) {
        if (existing.length == 0) {
            return "";
        }
        return existing[existing.length - 1] == '\n' ? BREAK : BREAK + BREAK;
    }

    private static byte[] read(Path path) {
        try {
            return Files.readAllBytes(path);
        } catch (IOException exception) {
            throw new UncheckedIOException("Reading %s failed".formatted(FILE), exception);
        }
    }

    /**
     * Asks Git about every probe of the guarantee.
     *
     * @return each pattern whose probe Git does not ignore, with what Git decided about it
     */
    public List<UnmetPattern> unmet() {
        List<IgnoredPattern> patterns = IgnoreGuarantee.carried().patterns();
        Map<String, IgnoreDecision> decisions = this.decisions(patterns.stream().map(IgnoredPattern::probe).toList());
        return patterns.stream()
            .map(pattern -> new UnmetPattern(pattern, decisions.getOrDefault(pattern.probe(), IgnoreDecision.NONE)))
            .filter(unmet -> !this.ignores(unmet.decision()))
            .toList();
    }

    private boolean ignores(IgnoreDecision decision) {
        return decision.matched() && !decision.reincludes() && this.inWorkingTree(decision.source());
    }

    /*
     * Git names a .gitignore relative to the top directory of its repository, whatever directory it was
     * asked from.
     */
    private boolean inWorkingTree(String source) {
        Path root = this.repository().top();
        Path file = root.resolve(source).normalize();
        boolean named = !source.isEmpty() && Optional.ofNullable(file.getFileName()).map(Path::toString)
            .filter(FILE::equals).isPresent();
        return named && file.startsWith(root) && !file.startsWith(root.resolve(GIT_DIRECTORY));
    }

    /*
     * Git answers every probe in the order it was asked about, as four fields closed by a zero byte
     * each: the file holding the deciding pattern, its line, the pattern, and the probe. A probe no
     * pattern decided comes back with the first three fields empty.
     */
    private Map<String, IgnoreDecision> decisions(List<String> probes) {
        List<String> arguments = List.of(
            "check-ignore", "--no-index", "--verbose", "--non-matching", "-z", "--stdin"
        );
        String asked = probes.stream().map(probe -> probe + "\0").collect(Collectors.joining());
        GitReply reply = this.git().answer(this.repository().root(), arguments, asked);
        if (reply.code() > 1) {
            throw new FailedRunException("Git could not tell which paths it ignores: %s".formatted(reply.reason()));
        }
        String[] fields = reply.output().split("\0", -1);
        return IntStream.iterate(0, start -> start + FIELDS < fields.length, start -> start + FIELDS)
            .mapToObj(
                start -> new IgnoreDecision(fields[start], fields[start + 1], fields[start + 2], fields[start + 3])
            ).collect(Collectors.toMap(IgnoreDecision::probe, Function.identity(), (first, _) -> first));
    }
}
