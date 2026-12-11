package eu.ciechanowiec.adocent.host.synchronization;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.function.Supplier;

/**
 * Original project files retained until synchronization has completed.
 *
 * <p>Each failed restoration is attached to the original failure, while the remaining originals
 * are still restored. Git creation and committing sit outside this file transaction.
 *
 * @param repository the repository whose paths were verified before capture
 * @param originals  the files as they stood before any synchronization write
 */
public record SynchronizationBackup(ProjectRepository repository, List<OriginalFile> originals) {

    public SynchronizationBackup {
        originals = List.copyOf(originals);
    }

    /**
     * Applies changes and restores every original file when they fail.
     *
     * @param changes the changes to apply
     * @return the files the changes wrote
     * @throws FailedRunException when the changes fail, after the original files are restored
     */
    public List<Synchronization.File> applied(Supplier<List<Synchronization.File>> changes) {
        try {
            return changes.get();
        } catch (FailedRunException exception) {
            this.restored(exception);
            throw exception;
        } catch (UncheckedIOException exception) {
            this.restored(exception);
            throw new FailedRunException(
                "Synchronizing project files failed: %s".formatted(exception.getMessage()), exception
            );
        }
    }

    private void restored(Throwable failure) {
        this.originals().reversed().forEach(original -> this.restored(original, failure));
    }

    private void restored(OriginalFile original, Throwable failure) {
        try {
            original.restored(this.repository());
        } catch (FailedRunException | UncheckedIOException exception) {
            failure.addSuppressed(exception);
        }
    }
}
