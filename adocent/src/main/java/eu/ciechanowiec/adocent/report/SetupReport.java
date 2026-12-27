package eu.ciechanowiec.adocent.report;

import eu.ciechanowiec.adocent.host.ShownPath;
import eu.ciechanowiec.adocent.host.synchronization.Synchronization;
import eu.ciechanowiec.adocent.host.synchronization.TreeEntry;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What an initialization shows the person who set a project up together with its Git repository.
 *
 * <p>A run that created the repository made its initial commit, and what the person wants to see then
 * is what they now have and what to do with it. The report draws the files as a tree instead of listing the ones the
 * run wrote, because
 * every one of them is new and a list would name the same files twice. Beside each file and directory
 * adocent wrote stands a note saying what it is for, and the report closes with the next steps from
 * an empty document to an exported one.
 *
 * <p>A directory is told apart from a file by its closing slash and by its color, the name a reader
 * opens first stands out, and the tree lines and the notes recede, so the names carry the page. The
 * tree is rooted at the full path of the project directory, which says where on the machine the
 * project now stands, while the heading names the directory alone.
 *
 * @param project  what the run set up and how it is named
 * @param tree     the entries of the file tree after the initial commit
 * @param counts   how many project files the run created, updated, removed, and left as they were
 * @param version  the adocent version the project files now match
 * @param elapsed  how long the run took
 * @param removed  the excluded guidelines removed during setup, named relative to the caller
 * @param launched whether the person has the installed command the next steps name
 */
public record SetupReport(
    SetupProject project, List<TreeEntry> tree, FileCounts counts, String version, Elapsed elapsed,
    List<String> removed,
    boolean launched
) {

    private static final String INDENT = "  ";

    private static final String STEP = "    ";

    private static final String BREAK = "\n";

    private static final String NOTHING = "";

    private static final String DIRECTORY_MARK = "/";

    private static final String README = "README.adoc";

    /*
     * The notes start a little further out than the widest noted name needs, so they read as an aside
     * rather than as a second column of names.
     */
    private static final int NOTE_GAP = 2;

    /**
     * Copies the tree so that a report states the tree it was written from.
     */
    public SetupReport {
        tree = List.copyOf(tree);
        removed = List.copyOf(removed);
    }

    /**
     * Reads the report off a run, when the run created the repository of the project.
     *
     * <p>Such a run made the initial commit. Any other run worked in a repository already in use and is
     * reported by {@link SynchronizationReport} instead.
     *
     * @param synchronization what the run did to the repository and to each project file
     * @param shown           how a path is written for the person who asked
     * @param version         the adocent version the project files now match
     * @param elapsed         how long the run took
     * @return the report of the run, or an empty result when the run made no initial commit
     */
    public static Optional<SetupReport> of(
        Synchronization synchronization, ShownPath shown, String version, Elapsed elapsed
    ) {
        return synchronization.commit().map(
            commit -> new SetupReport(
                project(synchronization, commit, shown), synchronization.tree(), counts(synchronization),
                version, elapsed, synchronization.files().stream()
                    .filter(file -> file.change() == Synchronization.Change.REMOVED)
                    .map(file -> shown.of(file.path())).toList(), true
            )
        );
    }

    /**
     * Gives the report for a person who has the installed command or lacks it, in which case the next
     * steps cannot name it.
     *
     * @param available whether the person has the installed command
     * @return the report, with the steps that run a command only when the person has it
     */
    public SetupReport withCommands(boolean available) {
        return new SetupReport(
            this.project(), this.tree(), this.counts(), this.version(), this.elapsed(), this.removed(), available
        );
    }

    private static SetupProject project(
        Synchronization synchronization, Synchronization.Commit commit, ShownPath shown
    ) {
        Path root = synchronization.root();
        Path readme = root.resolve(README);
        return new SetupProject(
            root,
            commit.abbreviated(),
            shown.of(readme),
            synchronization.files().contains(new Synchronization.File(readme, Synchronization.Change.CREATED))
        );
    }

    private static FileCounts counts(Synchronization synchronization) {
        return new FileCounts(
            counted(synchronization, Synchronization.Change.CREATED),
            counted(synchronization, Synchronization.Change.UPDATED),
            counted(synchronization, Synchronization.Change.REMOVED),
            counted(synchronization, Synchronization.Change.UNCHANGED)
        );
    }

    private static long counted(Synchronization synchronization, Synchronization.Change change) {
        return synchronization.files().stream().filter(file -> file.change() == change).count();
    }

    @Override
    public List<TreeEntry> tree() {
        return List.copyOf(this.tree);
    }

    /**
     * Writes the report.
     *
     * @param decoration how the stream the report goes to is written
     * @return the whole report, without a line break at its end
     */
    public String text(Decoration decoration) {
        return Stream.of(
            Stream.of(this.header(decoration), NOTHING),
            this.drawn(decoration),
            this.removed().stream().map(path -> INDENT + path + " removed"),
            Stream.of(NOTHING),
            this.steps(decoration),
            Stream.of(NOTHING),
            this.summary(decoration)
        ).flatMap(Function.identity())
            .collect(Collectors.joining(BREAK));
    }

    private String header(Decoration decoration) {
        return decoration.succeeded()
            + decoration.bold("Created a new adocent project in %s".formatted(this.project().name()));
    }

    private Stream<String> drawn(Decoration decoration) {
        TreeNotes notes = new TreeNotes(this.project().commit(), this.project().readmeCreated());
        Column measured = Column.of(
            this.tree().stream().filter(entry -> notes.of(entry).isPresent()).map(SetupReport::plain)
        );
        Column noted = new Column(measured.width() + NOTE_GAP);
        String root = INDENT + decoration.bold(decoration.blue(this.project().directory() + DIRECTORY_MARK));
        return Stream.concat(
            Stream.of(root),
            this.tree().stream().map(
                entry -> INDENT + decoration.faint(entry.branches()) + named(entry, decoration)
                    + notes.of(entry).map(note -> noted.filler(plain(entry)) + decoration.faint(note)).orElse(NOTHING)
            )
        );
    }

    private static String plain(TreeEntry entry) {
        return entry.branches() + shown(entry);
    }

    private static String shown(TreeEntry entry) {
        return entry.directory() ? entry.name() + DIRECTORY_MARK : entry.name();
    }

    private static String named(TreeEntry entry, Decoration decoration) {
        if (entry.directory()) {
            return decoration.bold(decoration.blue(shown(entry)));
        }
        return README.equals(entry.path()) ? decoration.bold(decoration.green(shown(entry))) : shown(entry);
    }

    private Stream<String> steps(Decoration decoration) {
        String readme = this.project().readme();
        Stream<String> writing = Stream.of(
            INDENT + decoration.bold("Next steps"), STEP + "1. Write " + decoration.bold(decoration.green(readme))
        );
        return this.launched() ? Stream.concat(writing, commands(decoration, readme)) : writing;
    }

    private static Stream<String> commands(Decoration decoration, String readme) {
        return Stream.of(
            STEP + "2. Check it:   " + decoration.cyan("adocent lint " + readme),
            STEP + "3. Export it:  " + decoration.cyan("adocent convert " + readme + " --to html --to pdf --to docx")
        );
    }

    private Stream<String> summary(Decoration decoration) {
        String stated = "Set up with adocent %s: %s".formatted(this.version(), this.counts().written());
        return Stream.of(
            decoration.succeeded() + decoration.green(stated),
            decoration.faint(INDENT + "Init took %s".formatted(this.elapsed().written()))
        );
    }
}
