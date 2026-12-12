package eu.ciechanowiec.adocent.convert.rendering;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * One conversion resource the adocent archive carries, written out as a file a converter can open.
 *
 * <p>Writing it is the one thing about the carried resources that can fail against the host rather
 * than against the archive, so it stands on its own: a failure nobody can provoke is a failure nobody
 * can be sure reports the file it was about.
 *
 * @param name the name the resource is carried under, which is the name it is written under
 */
record StagedFile(String name) {

    private static final String CARRIED = "/embedded/conversion/";

    /**
     * Writes the carried resource into one directory, to stand there for as long as the run lasts.
     *
     * @param directory the directory to write the resource into
     * @return the path the resource now stands at
     */
    Path writtenTo(Path directory) {
        Path target = directory.resolve(this.name());
        try {
            Files.write(target, new CarriedResource(CARRIED + this.name()).bytes());
            target.toFile().deleteOnExit();
            return target;
        } catch (IOException exception) {
            throw new FailedRunException(
                "The conversion resource %s cannot be written to %s".formatted(this.name(), target),
                exception
            );
        }
    }
}
