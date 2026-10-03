package eu.ciechanowiec.adocent.host;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The files of a repository drawn as a tree, the way the specification draws the project layout.
 *
 * <p>The tree is what a person who just set a project up reads to see what they now have, so it shows
 * the hidden files as well and puts the directories of each level before its files. The Git directory
 * is opened one level and no further, because what it holds below that is Git's bookkeeping. A
 * directory Git ignores is named and not opened, so a dependency directory of thousands of files takes
 * one line. A symbolic link is named and never followed.
 *
 * @param repository the repository whose files are drawn
 * @param git        the Git that says which directories it ignores
 */
record FileTree(ProjectRepository repository, GitProgram git) {

    private static final String GIT_DIRECTORY = ".git";

    private static final String DIRECTORY_MARK = "/";

    private static final Comparator<Path> ORDER = Comparator
        .comparing((Path path) -> !directory(path))
        .thenComparing(path -> path.getFileName().toString(), String.CASE_INSENSITIVE_ORDER)
        .thenComparing(path -> path.getFileName().toString());

    List<String> lines() {
        Drawing drawing = new Drawing(new Openable(this.repository().root(), this.ignoredDirectories()));
        drawing.drawn(this.repository().root(), "");
        return drawing.lines();
    }

    private static boolean directory(Path path) {
        return Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS);
    }

    /*
     * Git names every directory it ignores as a whole with a closing slash, and those are the
     * directories the tree does not open.
     */
    private Set<Path> ignoredDirectories() {
        Path root = this.repository().root();
        String listed = this.git().required(
            root, "Git could not list the paths it ignores",
            List.of("ls-files", "--others", "--ignored", "--exclude-standard", "--directory", "-z")
        ).output();
        return Arrays.stream(listed.split("\0"))
            .filter(entry -> entry.endsWith(DIRECTORY_MARK))
            .map(entry -> root.resolve(entry).normalize())
            .collect(Collectors.toUnmodifiableSet());
    }

    /*
     * Which directories the tree opens: every one but an ignored directory and anything below the Git
     * directory, which is itself opened.
     */
    private record Openable(Path root, Set<Path> ignored) {

        Openable {
            ignored = Set.copyOf(ignored);
        }

        boolean opens(Path directory) {
            Path git = this.root().resolve(GIT_DIRECTORY);
            return !this.ignored().contains(directory) && (directory.equals(git) || !directory.startsWith(git));
        }
    }

    /*
     * How one entry hangs from its directory: the branch drawn before its name, and what the lines of
     * the entries below it carry where the branch stood. The last entry of a directory closes the
     * branch, so nothing below it continues the line.
     */
    private enum Limb {

        MIDDLE("├── ", "│   "),

        LAST("└── ", "    ");

        private final String branch;

        private final String continuation;

        Limb(String branch, String continuation) {
            this.branch = branch;
            this.continuation = continuation;
        }

        static Limb of(boolean last) {
            return last ? LAST : MIDDLE;
        }

        String branch() {
            return this.branch;
        }

        String continuation() {
            return this.continuation;
        }
    }

    /*
     * The lines drawn so far, and which directories they open. Each entry is drawn as one line, and
     * a directory the tree opens is followed by the lines of its own entries.
     */
    private static final class Drawing {

        private final Openable openable;

        private final List<String> lines;

        Drawing(Openable openable) {
            this.openable = openable;
            this.lines = new ArrayList<>(List.of("."));
        }

        List<String> lines() {
            return List.copyOf(this.lines);
        }

        void drawn(Path directory, String prefix) {
            List<Path> entries = listed(directory);
            for (int index = 0; index < entries.size(); index++) {
                this.hung(entries.get(index), prefix, Limb.of(index == entries.size() - 1));
            }
        }

        private static List<Path> listed(Path directory) {
            try (Stream<Path> entries = Files.list(directory)) {
                return entries.sorted(ORDER).toList();
            } catch (IOException exception) {
                throw new UncheckedIOException("Reading %s failed".formatted(directory), exception);
            }
        }

        private void hung(Path entry, String prefix, Limb limb) {
            boolean folder = directory(entry);
            this.lines.add(prefix + limb.branch() + entry.getFileName() + (folder ? DIRECTORY_MARK : ""));
            if (folder && this.openable.opens(entry)) {
                this.drawn(entry, prefix + limb.continuation());
            }
        }
    }
}
