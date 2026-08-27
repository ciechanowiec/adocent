package eu.ciechanowiec.adocent.conformance;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.stream.Stream;
import lombok.SneakyThrows;

/**
 * This repository, copied into a workspace and run against by the commands.
 *
 * <p>The end-to-end reading is over the specification of this project, and the specification is a
 * file of this repository that the commands write beside. Converting it where it lies would leave
 * three outputs in the working tree, so the repository is copied into a workspace first. The
 * workspace is initialized the way the specification says a project repository is prepared, which
 * is what writes the files adocent keeps control of, and the project files of this repository are
 * then laid over the ones initialization wrote. The copy is what the run reads, so the reading is
 * over this repository rather than over a project invented for it.
 *
 * @param run the run over the copy
 */
record SpecificationRun(BoundaryRun run) {

    /**
     * The file of this repository the end-to-end reading is over.
     */
    static final String SPECIFICATION = "README.adoc";

    private static final Path PROJECT = Path.of(".adocent");

    private static final String SUFFIX = ".adoc";

    /**
     * Copies this repository into a workspace, as a project repository the commands accept.
     *
     * @param workspace the directory to copy this repository into
     * @return the run over that copy
     */
    @SneakyThrows
    static SpecificationRun over(Path workspace) {
        SpecificationRun run = new SpecificationRun(BoundaryRun.initialized(workspace));
        copied(workspace);
        Files.copy(Path.of(SPECIFICATION), workspace.resolve(SPECIFICATION));
        return run;
    }

    /**
     * Performs one command over the copy, the way the command line performs it.
     *
     * @param arguments the command and its arguments, as the command line would pass them
     * @return the exit code of the run and everything it wrote
     */
    Completion performed(String... arguments) {
        return this.run().performed(arguments);
    }

    /**
     * Gives the path one output of a conversion is written at.
     *
     * @param format the output format the conversion was asked for
     * @return the file that conversion writes beside the specification
     */
    Path output(String format) {
        return this.run().workspace().resolve(SPECIFICATION.replace(SUFFIX, ".%s".formatted(format)));
    }

    @SneakyThrows
    private static void copied(Path workspace) {
        Path target = workspace.resolve(PROJECT);
        try (Stream<Path> found = Files.walk(PROJECT)) {
            for (Path path : found.sorted(Comparator.comparing(Path::toString)).toList()) {
                Path beside = target.resolve(PROJECT.relativize(path).toString());
                Files.createDirectories(beside.getParent());
                if (Files.isRegularFile(path)) {
                    Files.copy(path, beside, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }
}
