package eu.ciechanowiec.adocent.host.guarded;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.synchronization.Synchronization;

/**
 * A file of the project whose effect every adocent project needs, in whatever words the file has it.
 */
public interface GuardedFile {

    /**
     * Gives the path of the file, relative to the project root.
     *
     * @return the path, as the project-file catalog writes it
     */
    String path();

    /**
     * Settles, before anything is written, that adding to the file can bring the effect about, as far as
     * the project can tell without writing.
     *
     * @throws FailedRunException when another file stands in the way
     */
    void attainable();

    /**
     * Adds lines that bring the effect about when a part of it is missing, and otherwise leaves the file
     * alone.
     *
     * @param file the file at the project root
     * @return how the file changed
     * @throws FailedRunException when the effect does not hold afterwards
     */
    Synchronization.Change ensured(SafePath file);

    /**
     * Stops the run unless the effect holds.
     *
     * @throws FailedRunException when a part of the effect is missing
     */
    void verified();
}
