package eu.ciechanowiec.adocent.fixture;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import lombok.SneakyThrows;

/**
 * The Git state a fixture document asks its workspace to be in.
 *
 * <p>Two source rules differ only in whether the document being checked is itself committed, so a
 * fixture about either of them has to say which of the two states it is written for. It says it in
 * a comment, which is markup the rules read past, and the comment names what is committed: the
 * document, the archived sources, both, or neither. A fixture that says nothing is left without a
 * repository at all, which is the third state and the one where neither rule speaks.
 *
 * <p>The comment can also ask for the archived sources to be written to after they were committed,
 * which is the one state neither committing nor leaving them out reaches: a source the repository
 * tracks and whose current bytes it has not recorded. A citation of such a source is pinned to bytes
 * that can still change, and nothing else a fixture can say produces it.
 *
 * @param workspace the directory the fixture was copied into
 */
record FixtureGit(Path workspace) {

    private static final Pattern DIRECTIVE = Pattern.compile(
        "^// adocent-fixture: git(.*)$", Pattern.MULTILINE
    );

    private static final String DOCUMENT = "document";

    private static final String SOURCES = "sources";

    private static final String CHANGED = "changed";

    private static final String CRLF = "crlf";

    private static final String HELD = ".adocent";

    private static final String ARCHIVE = ".adocent/resources/sources";

    private static final String WRITTEN = "\n";

    private static final int COMMITTED = 1;

    /**
     * Makes the workspace the repository the document asks for.
     *
     * @param written  the text of the fixture document
     * @param document the file the fixture document was copied to
     */
    void staged(CharSequence written, Path document) {
        directive(written).ifPresent(committed -> this.initialized(committed, document));
    }

    private void initialized(String committed, Path document) {
        this.said("init", "-q");
        Collection<String> added = new ArrayList<>();
        if (committed.contains(CRLF)) {
            this.crlfArchives();
            added.add(".gitattributes");
        }
        if (committed.contains(DOCUMENT)) {
            added.add(document.getFileName().toString());
        }
        if (committed.contains(SOURCES)) {
            added.add(HELD);
        }
        this.recorded(added);
        if (committed.contains(CHANGED)) {
            this.rewritten();
        }
    }

    private void recorded(Collection<String> paths) {
        if (!paths.isEmpty()) {
            this.added(paths);
            this.said("commit", "-q", "-m", "The fixture as it stands");
        }
    }

    /*
     * The worktree keeps CRLF while text attributes make Git store LF, reproducing a clean
     * status whose raw archive bytes are not the committed bytes.
     */
    @SneakyThrows
    private void crlfArchives() {
        Files.writeString(this.workspace().resolve(".gitattributes"), "* text=auto eol=lf\n");
        try (Stream<Path> found = Files.walk(this.workspace().resolve(ARCHIVE))) {
            for (Path file : found.filter(Files::isRegularFile).toList()) {
                Files.writeString(file, Files.readString(file).replace("\r\n", "\n").replace("\n", "\r\n"));
            }
        }
    }

    /*
     * Every archived source is written to after the commit, which leaves the repository tracking
     * bytes that are no longer the bytes on disk.
     */
    @SneakyThrows
    private void rewritten() {
        try (Stream<Path> found = Files.walk(this.workspace().resolve(ARCHIVE))) {
            for (Path file : found.filter(Files::isRegularFile).toList()) {
                Files.writeString(file, WRITTEN, StandardOpenOption.APPEND);
            }
        }
    }

    private void added(Collection<String> paths) {
        Collection<String> arguments = new ArrayList<>(List.of("add", "--"));
        arguments.addAll(paths);
        this.said(arguments.toArray(String[]::new));
    }

    @SneakyThrows
    private void said(String... question) {
        List<String> arguments = new ArrayList<>(
            List.of(
                "git", "-C", this.workspace().toString(),
                "-c", "init.defaultBranch=main",
                "-c", "commit.gpgsign=false",
                "-c", "user.name=adocent",
                "-c", "user.email=adocent@example.invalid"
            )
        );
        arguments.addAll(List.of(question));
        Process run = new ProcessBuilder(arguments)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start();
        if (run.waitFor() != 0) {
            throw new IOException("The fixture repository could not be made by %s".formatted(question[0]));
        }
    }

    private static Optional<String> directive(CharSequence written) {
        Matcher found = DIRECTIVE.matcher(written);
        return found.results().map(match -> match.group(COMMITTED)).findFirst();
    }
}
