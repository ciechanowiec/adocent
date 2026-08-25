package eu.ciechanowiec.adocent.rule;

import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.host.CarriedResource;
import eu.ciechanowiec.adocent.host.ControlledFiles;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * One creation of a custom rule file carrying placeholder behavior.
 *
 * <p>The file is created where a compiled rule is looked for, under the name the rule ID is built
 * from, and it is written from a template the JAR carries so that it compiles against the custom
 * rule API without an edit. The repository has to be initialized first, because an author who has
 * not run initialization has no rules directory to put the file in and no schema to configure it
 * against.
 *
 * @param workingDirectory the directory the run starts from, used to find the project repository
 * @param ruleName         the PascalCase name the rule takes
 */
public record RuleCreation(Path workingDirectory, String ruleName) {

    private static final String GROUP = "Project";

    private static final String TEMPLATE = "/rule/custom-rule-template.txt";

    private static final String PLACEHOLDER = "__RULE_NAME__";

    private static final String DIRECTORY = ".adocent/rules";

    /**
     * Writes the rule file and names it.
     *
     * @return the path of the created file, relative to the project repository root
     * @throws FailedRunException when the name is not PascalCase, when the repository is not
     *                            initialized, or when the path is already taken
     */
    public String performed() {
        RuleId identifier = this.named();
        new ControlledFiles(this.workingDirectory()).verified();
        ProjectRepository repository = ProjectRepository.requiredAt(this.workingDirectory());
        String relative = "%s/%s.java".formatted(DIRECTORY, this.ruleName());
        Path target = repository.required(repository.root().resolve(relative)).value();
        if (Files.exists(target)) {
            throw new FailedRunException(
                "%s already exists, and adocent overwrites no existing path".formatted(relative)
            );
        }
        written(target, new CarriedResource(TEMPLATE).text().replace(PLACEHOLDER, identifier.name()));
        return relative;
    }

    private RuleId named() {
        return RuleId.written("%s.%s".formatted(GROUP, this.ruleName()))
            .orElseThrow(
                () -> new FailedRunException(
                    "The rule name %s is not a PascalCase name".formatted(this.ruleName())
                )
            );
    }

    private static void written(Path target, CharSequence source) {
        try {
            Files.writeString(
                target, source, StandardOpenOption.CREATE_NEW,
                StandardOpenOption.WRITE
            );
        } catch (IOException exception) {
            throw new UncheckedIOException("Writing %s failed".formatted(target), exception);
        }
    }
}
