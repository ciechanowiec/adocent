package eu.ciechanowiec.adocent.cli.packaged;

import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;

/**
 * A run {@link TracedRun} started, while it is running.
 *
 * @param process the process of the run
 * @param written the file the standard output of the run goes to
 */
record LiveRun(Process process, Path written) {

    /**
     * Reads what the run has written to its standard output so far.
     *
     * @return the output so far
     */
    @SneakyThrows
    String produced() {
        return Files.readString(this.written());
    }

    /**
     * Asks the run to stop the way a person stopping it from the terminal does, which lets it end
     * through its shutdown hooks.
     */
    void stopped() {
        this.process().destroy();
    }
}
