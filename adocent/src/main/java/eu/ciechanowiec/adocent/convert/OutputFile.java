package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.convert.rendering.Rendering;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * The file one output format writes for the document it was produced from.
 *
 * <p>The name is the one the output format writes for the document. Content reaches the file
 * through a scratch file next to it and a single move, so a reader of the output file sees either
 * the whole previous conversion or the whole new one. A conversion that fails leaves no scratch
 * file and leaves the output file untouched.
 *
 * <p>Both the output file and the scratch file are paths adocent writes, so each passes project path
 * safety in its own right rather than on the strength of the document they were named after. A
 * document that stayed inside the repository says nothing about the file named beside it, and a
 * symbolic link waiting under either name would send a whole conversion out of the repository and
 * then move the link onto the output path, where the result reads as an ordinary file.
 *
 * @param repository the project repository the written paths have to stay inside
 * @param document   the document being converted
 * @param format     the output format this file holds
 * @param suffix     what the name carries after the name of the document, empty without a
 *                   conversion profile
 * @param placement  where the file goes
 */
record OutputFile(
    ProjectRepository repository, SafePath document, OutputFormat format, String suffix, OutputPlacement placement
) {

    private static final String SCRATCH_SUFFIX = ".part";

    OutputFile(ProjectRepository repository, SafePath document, OutputFormat format) {
        this(repository, document, format, "", OutputPlacement.beside());
    }

    Path path() {
        Path input = this.document().value();
        return this.verified(this.placement().of(input, this.format().filename(input, this.suffix())));
    }

    void replacedBy(Rendering rendering) {
        Path target = this.path();
        Path scratch = this.verified(target.resolveSibling(target.getFileName() + SCRATCH_SUFFIX));
        created(target);
        boolean written = false;
        try {
            rendering.into(scratch);
            moved(scratch, target);
            written = true;
        } finally {
            if (!written) {
                discarded(scratch);
            }
        }
    }

    private Path verified(Path written) {
        return this.repository().required(written).value();
    }

    private static void created(Path target) {
        try {
            Files.createDirectories(target.resolveSibling("."));
        } catch (IOException exception) {
            throw new FailedRunException(
                "The directory of the output file %s cannot be created".formatted(target), exception
            );
        }
    }

    private static void moved(Path scratch, Path target) {
        try {
            Files.move(
                scratch, target,
                StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING
            );
        } catch (IOException exception) {
            throw new FailedRunException(
                "The output file %s cannot be replaced".formatted(target), exception
            );
        }
    }

    /*
     * Takes the scratch file away from a conversion that failed. What went wrong is what the run
     * reports, so a cleanup that cannot finish leaves the scratch file where it lies rather than
     * raising a second failure over the one already on its way out.
     */
    private static void discarded(Path scratch) {
        try {
            Files.deleteIfExists(scratch);
        } catch (IOException _) {
            // The failure the run is already reporting is the one worth reading.
        }
    }
}
