package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.host.ExternalCall;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringWriter;
import java.nio.ByteBuffer;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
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
final class GitState {

    private static final int GROUP = 512;

    private static final int OBJECT_AT = 2;

    private static final Pattern SPACE = Pattern.compile(" ");

    private static final Pattern RECORD = Pattern.compile("\0");

    private static final String FAILURE = "Git committed-source evidence could not be read";

    private final ProjectRepository repository;

    private final Optional<String> commit;

    GitState(ProjectRepository repository) {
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
                        "diff", "--cached", "--no-ext-diff", "--no-renames", "--name-only", "-z",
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
        try {
            return this.compared(blobs, Files.createTempFile("adocent-git-blobs-", ".txt"));
        } catch (IOException exception) {
            throw new FailedRunException(FAILURE + ": " + exception, exception);
        }
    }

    private Map<String, GitBytes> compared(Map<String, String> blobs, Path input) throws IOException {
        try {
            Files.writeString(input, String.join("\n", blobs.values()) + "\n", StandardCharsets.US_ASCII);
            byte[] output = this.answer(List.of("cat-file", "--batch"), Optional.of(input)).required();
            return new GitBlobs(output).compared(this.repository, blobs);
        } finally {
            Files.delete(input);
        }
    }

    private Optional<String> resolved() {
        Reply head = this.answer(List.of("rev-parse", "--verify", "--quiet", "HEAD^{commit}"), Optional.empty());
        if (head.code() == 0) {
            return Optional.of(head.text().strip());
        }
        String branch = this.text(List.of("symbolic-ref", "--quiet", "HEAD")).strip();
        Reply reference = this.answer(List.of("show-ref", "--verify", "--quiet", branch), Optional.empty());
        if (reference.code() == 1) {
            return Optional.empty();
        }
        throw new FailedRunException(FAILURE + ": HEAD does not resolve to a commit");
    }

    private String text(Collection<String> question) {
        return new String(this.answer(question, Optional.empty()).required(), StandardCharsets.UTF_8);
    }

    private Reply answer(Collection<String> question, Optional<Path> input) {
        List<String> arguments = Stream.concat(
            Stream.of("git", "--no-replace-objects", "--literal-pathspecs", "-C", this.repository.root().toString()),
            question.stream()
        ).toList();
        ProcessBuilder builder = new ProcessBuilder(arguments);
        builder.environment().put("GIT_NO_LAZY_FETCH", "1");
        input.ifPresent(path -> builder.redirectInput(path.toFile()));
        try {
            return completed(builder, Files.createTempFile("adocent-git-errors-", ".txt"));
        } catch (IOException exception) {
            throw new FailedRunException(FAILURE + ": " + exception, exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new FailedRunException(FAILURE + ": " + exception, exception);
        }
    }

    private static Reply completed(ProcessBuilder builder, Path errors) throws IOException, InterruptedException {
        try {
            builder.redirectError(errors.toFile());
            return completed(builder.start(), errors);
        } finally {
            Files.delete(errors);
        }
    }

    private static Reply completed(Process process, Path errors) throws IOException, InterruptedException {
        ExternalCall call = new ExternalCall(process);
        try {
            byte[] bytes = call.bytes();
            int code = call.ended().orElseThrow(() -> new FailedRunException(FAILURE + ": timed out"));
            return new Reply(code, ByteBuffer.wrap(bytes), diagnostic(errors));
        } finally {
            call.discarded();
        }
    }

    private static String diagnostic(Path errors) throws IOException {
        CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPLACE)
            .onUnmappableCharacter(CodingErrorAction.REPLACE);
        try (
            InputStream stream = Files.newInputStream(errors);
            Reader reader = new InputStreamReader(stream, decoder)
        ) {
            StringWriter written = new StringWriter();
            reader.transferTo(written);
            return written.toString().lines().collect(Collectors.joining(" "));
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

    private record Reply(int code, ByteBuffer bytes, String diagnostic) {

        private Reply {
            bytes = bytes.asReadOnlyBuffer();
        }

        private byte[] required() {
            if (this.code() != 0) {
                throw new FailedRunException(FAILURE + ": exit " + this.code() + ": " + this.diagnostic());
            }
            byte[] result = new byte[this.bytes().remaining()];
            this.bytes().duplicate().get(result);
            return result;
        }

        private String text() {
            return new String(this.required(), StandardCharsets.UTF_8);
        }
    }
}
