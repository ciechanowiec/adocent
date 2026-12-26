package eu.ciechanowiec.adocent.report;

import eu.ciechanowiec.adocent.host.ShownPath;
import eu.ciechanowiec.adocent.host.synchronization.Synchronization;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What an initialization shows the person who asked for it, in a Git repository that was already there.
 *
 * <p>Only the files the run changed are named, because a file left as it was asks nothing of the
 * person reading, and a report listing every project file on every run would bury the one that
 * changed. The summary counts every kind of change the run made and names the adocent version the
 * project files now match, which is what tells a reader whether an upgrade reached the project.
 *
 * <p>A project set up inside another one is named as such, because the person may have meant to
 * synchronize the project around it, and the command works on the directory it is run in.
 *
 * @param changed   the files the run created, updated, or removed, in synchronization order
 * @param unchanged how many project files the run left as they were
 * @param enclosing the root of the project the run set this one up inside, when there is one
 * @param version   the adocent version the project files now match
 * @param elapsed   how long the run took
 */
public record SynchronizationReport(
    List<ChangedFile> changed, long unchanged, Optional<String> enclosing, String version, Elapsed elapsed
) {

    /**
     * The change of a file the run wrote where nothing stood.
     */
    public static final String CREATED = "created";

    /**
     * The change of a file the run replaced because its bytes differed.
     */
    public static final String UPDATED = "updated";

    /**
     * The change of a guideline excluded by the project configuration.
     */
    public static final String REMOVED = "removed";

    private static final String INDENT = "  ";

    private static final String SEPARATE
        = INDENT + "This directory is now a project of its own, apart from the project in %s";

    private static final String BREAK = "\n";

    private static final String NOTHING = "";

    private static final String SEPARATOR = ", ";

    private static final String UNCHANGED = "unchanged";

    private static final Map<Synchronization.Change, String> CHANGES = Map.of(
        Synchronization.Change.CREATED, CREATED,
        Synchronization.Change.UPDATED, UPDATED,
        Synchronization.Change.REMOVED, REMOVED
    );

    /**
     * Copies the files so that a report states the files it was written from.
     */
    public SynchronizationReport {
        changed = List.copyOf(changed);
    }

    /**
     * Reads the report off what a run did.
     *
     * <p>The files are named relative to the directory the run was started in, the way the author reads
     * them from there, and the files the run left as they were are counted rather than named.
     *
     * @param synchronization what the run did to each project file
     * @param shown           how a path is written for the person who asked
     * @param version         the adocent version the project files now match
     * @param elapsed         how long the run took
     * @return the report of the run
     */
    public static SynchronizationReport of(
        Synchronization synchronization, ShownPath shown, String version, Elapsed elapsed
    ) {
        List<ChangedFile> changed = synchronization.files().stream()
            .filter(file -> CHANGES.containsKey(file.change()))
            .map(
                file -> new ChangedFile(
                    shown.of(file.path()), Optional.ofNullable(CHANGES.get(file.change())).orElseThrow()
                )
            ).toList();
        return new SynchronizationReport(
            changed, synchronization.files().size() - (long) changed.size(),
            synchronization.enclosing().map(shown::of), version, elapsed
        );
    }

    @Override
    public List<ChangedFile> changed() {
        return List.copyOf(this.changed);
    }

    /**
     * Writes the report.
     *
     * @param decoration how the stream the report goes to is written
     * @return the whole report, without a line break at its end
     */
    public String text(Decoration decoration) {
        Stream<String> files = this.changed().isEmpty()
            ? Stream.empty()
            : Stream.concat(this.files(decoration), Stream.of(NOTHING));
        return Stream.of(files, this.summary(decoration), this.separation()).flatMap(Function.identity())
            .collect(Collectors.joining(BREAK));
    }

    private Stream<String> separation() {
        return this.enclosing().stream().map(SEPARATE::formatted);
    }

    private Stream<String> files(Decoration decoration) {
        Column name = Column.of(this.changed().stream().map(ChangedFile::name));
        return this.changed().stream().map(
            file -> INDENT + decoration.succeeded() + decoration.bold(file.name()) + name.filler(file.name())
                + decoration.faint(file.change())
        );
    }

    private Stream<String> summary(Decoration decoration) {
        String pattern = this.changed().isEmpty()
            ? "The project files already match adocent %s: %s"
            : "Synchronized the project files with adocent %s: %s";
        String stated = pattern.formatted(this.version(), this.counts());
        return Stream.of(
            decoration.succeeded() + decoration.green(stated),
            decoration.faint(INDENT + "Init took %s".formatted(this.elapsed().written()))
        );
    }

    /*
     * A kind of change the run did not make is left out rather than written with a zero, the way the
     * summary of a lint leaves out a severity no finding carries.
     */
    private String counts() {
        return Stream.of(
            Map.entry(CREATED, this.made(CREATED)),
            Map.entry(UPDATED, this.made(UPDATED)),
            Map.entry(REMOVED, this.made(REMOVED)),
            Map.entry(UNCHANGED, this.unchanged())
        ).filter(counted -> counted.getValue() > 0)
            .map(counted -> "%d %s".formatted(counted.getValue(), counted.getKey()))
            .collect(Collectors.joining(SEPARATOR));
    }

    private long made(String change) {
        return this.changed().stream().filter(file -> file.change().equals(change)).count();
    }
}
