package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import lombok.SneakyThrows;

/*
 * The specification of this project, staged in a repository a conversion reads.
 *
 * The document is the real one and the configuration is the real one, because what the end-to-end
 * reading is about is a conversion of a document of real length under the settings this repository
 * actually converts it under. Only those two are staged: a conversion reads the configuration file
 * for the fragments and resources it is styled by, and reads nothing else of a project repository.
 */
record SpecificationWorkspace(ConvertWorkspace repository) {

    private static final String SPECIFICATION = "README.adoc";

    private static final Path CONFIGURATION = Path.of(".adocent", "adocent.yaml");

    private static final String OUTPUT = "README.docx";

    /**
     * Stages the specification and the configuration of this repository in a directory.
     *
     * @param root the directory to stage them in
     * @return the workspace the conversion is run in
     */
    @SneakyThrows
    static SpecificationWorkspace at(Path root) {
        Path configuration = root.resolve(CONFIGURATION);
        Files.createDirectories(configuration.getParent());
        Files.copy(CONFIGURATION, configuration);
        return new SpecificationWorkspace(ConvertWorkspace.at(root));
    }

    /**
     * Converts the specification into DOCX, calling the given program where Pandoc is called.
     *
     * @param pandoc the executable adocent calls in the place of the Pandoc command
     * @return the file the conversion wrote beside the specification
     */
    @SneakyThrows
    Path docx(RecordingPandoc pandoc) {
        Path root = this.repository().root();
        new ConversionRun(
            ProjectRuleSet.of(root),
            this.repository().written(SPECIFICATION, Files.readString(Path.of(SPECIFICATION))),
            pandoc.command()
        ).produced(Set.of(OutputFormat.DOCX));
        return root.resolve(OUTPUT);
    }
}
