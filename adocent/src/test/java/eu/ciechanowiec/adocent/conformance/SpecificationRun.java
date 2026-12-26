package eu.ciechanowiec.adocent.conformance;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.host.Checkout;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import lombok.SneakyThrows;

/**
 * This repository's specification and writing guidelines, copied into a workspace for the commands.
 *
 * <p>The end-to-end checks read this repository's documents with its real project settings.
 * Conversion writes beside its input, so the documents are copied into a workspace first. The
 * workspace is initialized the way the specification says a project repository is prepared, which
 * is what writes the files adocent keeps control of, and the project files of this repository are
 * then laid over the ones initialization wrote. The copy is what the run reads, so each reading is
 * over this repository rather than over a project invented for it.
 *
 * @param run the run over the copy
 */
record SpecificationRun(CommandRun run) {

    /**
     * The file of this repository the end-to-end reading is over.
     */
    static final String SPECIFICATION = "README.adoc";

    /**
     * The product specification and both writing guidelines checked by the build.
     */
    static final List<String> DOCUMENTS = List.of(
        SPECIFICATION, "README-guideline-writing.adoc", "README-guideline-writing.pl.adoc"
    );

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
        SpecificationRun run = new SpecificationRun(CommandRun.inRepositoryAt(workspace).initialized());
        copiedDocuments(workspace);
        return run;
    }

    @SneakyThrows
    private static void copiedDocuments(Path workspace) {
        copied(workspace, PROJECT);
        copied(workspace, Path.of("adocent/src/main/resources/reference"));
        copied(workspace, Path.of(".agents/skills/guideline-review"));
        for (String name : DOCUMENTS) {
            Files.copy(Checkout.resolved(name), workspace.resolve(name), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /**
     * Performs one command over the copy, the way the command line performs it.
     *
     * @param arguments the command and its arguments, as the command line would pass them
     * @return the exit code of the run and everything it wrote
     */
    Outcome performed(String... arguments) {
        return this.run().perform(arguments);
    }

    /**
     * Gives the path one output of a conversion is written at.
     *
     * @param format the output format the conversion was asked for
     * @return the file that conversion writes beside the specification
     */
    Path output(String format) {
        return this.run().workingDirectory().resolve(SPECIFICATION.replace(SUFFIX, ".%s".formatted(format)));
    }

    @SneakyThrows
    private static void copied(Path workspace, Path directory) {
        Path source = Checkout.root().resolve(directory);
        Path target = workspace.resolve(directory);
        try (Stream<Path> found = Files.walk(source)) {
            for (Path path : found.sorted(Comparator.comparing(Path::toString)).toList()) {
                Path beside = target.resolve(source.relativize(path).toString());
                Files.createDirectories(beside.getParent());
                if (Files.isRegularFile(path)) {
                    Files.copy(path, beside, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }
}
