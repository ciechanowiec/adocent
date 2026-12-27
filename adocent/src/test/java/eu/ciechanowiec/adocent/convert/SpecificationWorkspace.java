package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.host.Checkout;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Stream;
import lombok.SneakyThrows;

/*
 * The specification of this project, staged in a repository a conversion reads.
 *
 * The document is the real one and the configuration is the real one, because what the end-to-end
 * reading is about is a conversion of a document of real length under the settings this repository
 * actually converts it under. The catalogs the specification includes are staged beside it, under
 * the paths it includes them from, because a conversion reads them into the document. Nothing else
 * is staged: a conversion reads the configuration file for the fragments and resources it is styled
 * by, and reads nothing else of a project repository.
 */
record SpecificationWorkspace(ConvertWorkspace repository) {

    private static final String SPECIFICATION = "README.adoc";

    private static final Path CONFIGURATION = Path.of(".adocent", "adocent.yaml");

    private static final String OUTPUT = "README.docx";

    private static final Path INCLUDED = Path.of("adocent", "src", "main", "resources", "reference");

    /**
     * Stages the specification, the catalogs it includes and the configuration of this repository in
     * a directory.
     *
     * @param root the directory to stage them in
     * @return the workspace the conversion is run in
     */
    @SneakyThrows
    static SpecificationWorkspace at(Path root) {
        Path configuration = root.resolve(CONFIGURATION);
        Files.createDirectories(configuration.getParent());
        Files.copy(Checkout.root().resolve(CONFIGURATION), configuration);
        Path included = Files.createDirectories(root.resolve(INCLUDED));
        try (Stream<Path> catalogs = Files.list(Checkout.root().resolve(INCLUDED))) {
            for (Path catalog : catalogs.filter(Files::isRegularFile).toList()) {
                Files.copy(catalog, included.resolve(catalog.getFileName()));
            }
        }
        return new SpecificationWorkspace(ConvertWorkspace.at(root));
    }

    /**
     * Converts the specification into DOCX.
     *
     * @return the file the conversion wrote beside the specification
     */
    @SneakyThrows
    Path docx() {
        Path root = this.repository().root();
        new ConversionRun(
            ProjectRuleSet.of(root),
            this.repository().written(SPECIFICATION, Files.readString(Checkout.resolved(SPECIFICATION)))
        ).produced(Set.of(OutputFormat.DOCX), OutputPlacement.beside());
        return root.resolve(OUTPUT);
    }
}
