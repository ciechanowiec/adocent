package eu.ciechanowiec.adocent.host.initialization;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.InitCommand;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.synchronization.StagedPath;
import eu.ciechanowiec.adocent.host.synchronization.Synchronization;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.stream.Stream;

/**
 * A symbolic link adocent puts in a project, so that a tool reading another directory finds the same files.
 *
 * <p>Project path safety refuses every other link. This one is written by adocent alone, its target is
 * compared as text, and adocent never reads or writes a file through it. The directory that holds it is one
 * the layout names, so project path safety has verified that directory before a link in it is touched.
 *
 * <p>A directory that holds nothing but {@code SKILL.md} gives way to the link. Anything else at the path may be
 * the author's work and stops the run.
 *
 * @param repository the repository the link belongs to
 * @param path       the path of the link, relative to the project root
 * @param target     where the link leads, relative to the directory that holds it
 */
record ControlledLink(ProjectRepository repository, String path, String target) {

    private static final String SKILL = "SKILL.md";

    /**
     * Verifies that the link stands and leads where the layout says.
     *
     * @throws FailedRunException when something else, or nothing, stands at the path
     */
    void verified() {
        if (!this.current()) {
            throw new FailedRunException(
                "The project layout requires %s to be a symbolic link to %s. %s".formatted(
                    this.path(), this.target(), this.repository().remedy()
                )
            );
        }
    }

    /**
     * Verifies that writing the link would remove nothing of the author's.
     *
     * @throws FailedRunException when a file, or a directory holding more than {@code SKILL.md},
     *                            stands at the path
     */
    void replaceable() {
        Path link = this.location();
        boolean free = Files.notExists(link, LinkOption.NOFOLLOW_LINKS) || Files.isSymbolicLink(link);
        if (!free && !holdsOnlySkill(link)) {
            throw new FailedRunException(
                ("%s has to be a symbolic link to %s, but other files occupy the path. "
                    + "Move them elsewhere and run %s again").formatted(link, this.target(), InitCommand.quoted())
            );
        }
    }

    /**
     * Says what writing the link will do, which can be told only before it is written.
     *
     * @return the link and the change the run makes to it
     */
    Synchronization.File planned() {
        Path link = this.location();
        Synchronization.Change change = Files.exists(link, LinkOption.NOFOLLOW_LINKS)
            ? Synchronization.Change.UPDATED
            : Synchronization.Change.CREATED;
        return new Synchronization.File(link, this.current() ? Synchronization.Change.UNCHANGED : change);
    }

    /**
     * Writes the link where it is missing or leads elsewhere.
     *
     * <p>The link is made under a staged name first, so a file system that refuses links fails the run while
     * what stood at the path still stands.
     *
     * @throws UncheckedIOException when the link cannot be written
     */
    void written() {
        if (this.current()) {
            return;
        }
        Path link = this.location();
        StagedPath staged = new StagedPath(link);
        try {
            Files.deleteIfExists(staged.value());
            Files.createSymbolicLink(staged.value(), Path.of(this.target()));
            if (Files.isDirectory(link, LinkOption.NOFOLLOW_LINKS)) {
                Files.deleteIfExists(link.resolve(SKILL));
                Files.delete(link);
            }
            staged.moved();
        } catch (IOException exception) {
            staged.discarded();
            throw new UncheckedIOException("Linking %s to %s failed".formatted(link, this.target()), exception);
        }
    }

    private boolean current() {
        Path link = this.location();
        try {
            return Files.isSymbolicLink(link) && Path.of(this.target()).equals(Files.readSymbolicLink(link));
        } catch (IOException exception) {
            throw new UncheckedIOException("Reading the link %s failed".formatted(link), exception);
        }
    }

    private Path location() {
        return this.repository().root().resolve(this.path());
    }

    private static boolean holdsOnlySkill(Path directory) {
        if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {
            return false;
        }
        Path skill = directory.resolve(SKILL);
        try (Stream<Path> entries = Files.list(directory)) {
            return entries.allMatch(entry -> entry.equals(skill) && Files.isRegularFile(entry));
        } catch (IOException exception) {
            throw new UncheckedIOException("Reading the directory %s failed".formatted(directory), exception);
        }
    }
}
