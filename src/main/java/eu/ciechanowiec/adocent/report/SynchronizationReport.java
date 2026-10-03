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
 * <p>A run that set a new project up names the repository it created and the initial commit it made,
 * and draws the files that commit left behind, so the person sees what they now have.
 *
 * @param changed   the files the run created or updated, in the order the run synchronized them
 * @param unchanged how many project files the run left as they were
 * @param setup     what the run did to set a new project up
 * @param version   the adocent version the project files now match
 * @param elapsed   how long the run took
 */
public record SynchronizationReport(
    List<ChangedFile> changed, long unchanged, ProjectSetup setup, String version, Elapsed elapsed
) {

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
        Stream<String> sections = Stream.of(
            this.files(decoration).toList(), this.founded(decoration), this.drawn()
        )
            .filter(section -> !section.isEmpty())
            .flatMap(section -> Stream.concat(section.stream(), Stream.of(NOTHING)));
        return Stream.concat(sections, this.summary(decoration)).collect(Collectors.joining(BREAK));
    }

    private List<String> founded(Decoration decoration) {
        Stream<String> repository = this.setup().repositoryCreated()
            ? Stream.of("Created a Git repository")
            : Stream.empty();
        Stream<String> commit = this.setup().commit().stream().map("Committed %s"::formatted);
        return Stream.concat(repository, commit)
            .map(line -> INDENT + decoration.succeeded() + line)
            .toList();
    }

    private List<String> drawn() {
        return this.setup().tree().stream().map(line -> INDENT + line).toList();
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
