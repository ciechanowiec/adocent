package eu.ciechanowiec.adocent.report;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What an initialization shows the person who asked for it.
 *
 * <p>Only the files the run changed are named, because a file left as it was asks nothing of the
 * person reading, and a report listing every project file on every run would bury the one that
 * changed. The summary counts every kind of change the run made and names the adocent version the
 * project files now match, which is what tells a reader whether an upgrade reached the repository.
 *
 * @param changed   the files the run created or updated, in the order the run synchronized them
 * @param unchanged how many project files the run left as they were
 * @param version   the adocent version the project files now match
 * @param elapsed   how long the run took
 */
public record SynchronizationReport(List<ChangedFile> changed, long unchanged, String version, Elapsed elapsed) {

    /**
     * The change of a file the run wrote where nothing stood.
     */
    public static final String CREATED = "created";

    /**
     * The change of a file the run replaced because its bytes differed.
     */
    public static final String UPDATED = "updated";

    private static final String INDENT = "  ";

    private static final String BREAK = "\n";

    private static final String NOTHING = "";

    private static final String SEPARATOR = ", ";

    private static final String UNCHANGED = "unchanged";

    /**
     * Copies the files so that a report states the files it was written from.
     */
    public SynchronizationReport {
        changed = List.copyOf(changed);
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
        return Stream.concat(files, this.summary(decoration)).collect(Collectors.joining(BREAK));
    }

    private Stream<String> files(Decoration decoration) {
        Column name = Column.of(this.changed().stream().map(ChangedFile::name));
        return this.changed().stream().map(
            file -> INDENT + decoration.succeeded() + decoration.bold(file.name()) + name.filler(file.name())
                + decoration.faint(file.change())
        );
    }

    private Stream<String> summary(Decoration decoration) {
        String stated = this.changed().isEmpty()
            ? "The project files already match adocent %s: %s".formatted(this.version(), this.counts())
            : "Synchronized the project files with adocent %s: %s".formatted(this.version(), this.counts());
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
            Map.entry(UNCHANGED, this.unchanged())
        )
            .filter(counted -> counted.getValue() > 0)
            .map(counted -> "%d %s".formatted(counted.getValue(), counted.getKey()))
            .collect(Collectors.joining(SEPARATOR));
    }

    private long made(String change) {
        return this.changed().stream().filter(file -> file.change().equals(change)).count();
    }
}
