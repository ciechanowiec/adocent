package eu.ciechanowiec.adocent.lint;

import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.GitProgram;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.initialization.ControlledFiles;
import eu.ciechanowiec.adocent.host.initialization.GuardedFiles;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import java.nio.file.Path;

/**
 * The verification every lint makes of its project before it reads a document.
 *
 * <p>The files adocent controls are verified first, then the effect of the files it guards, such as
 * which paths Git ignores, and only then are the rules loaded. The lint command and the lint of
 * a preview both start here, so the two report the same findings, or the same reason there are none.
 *
 * @param root the directory the project files are read from
 * @param git  the Git the guarded files are read with, which is asked as a document run asks it
 */
public record LintPreflight(Path root, GitProgram git) {

    /**
     * Keeps the Git given, told to answer from the repository alone.
     */
    public LintPreflight {
        git = git.documentary();
    }

    /**
     * Verifies the project, then checks the document.
     *
     * @param document the document to check
     * @return what {@link LintRun#result()} returns for the document
     * @throws FailedRunException when the project fails a verification, or when the lint run stops
     */
    public LintResult checked(SafePath document) {
        return this.verified(document).result();
    }

    /**
     * Verifies the project, then checks a document already parsed from the files as they stand now.
     *
     * @param document the document to check
     * @param parsed   the document parsed from the files as they stand now
     * @return what {@link LintRun#result(ParsedDocument)} returns for the document
     * @throws FailedRunException when the project fails a verification, or when the lint run stops
     */
    public LintResult checked(SafePath document, ParsedDocument parsed) {
        return this.verified(document).result(parsed);
    }

    private LintRun verified(SafePath document) {
        new ControlledFiles(this.root()).verified();
        new GuardedFiles(ProjectRepository.requiredAt(this.root()), this.git()).verified();
        return new LintRun(ProjectRuleSet.of(this.root()), document);
    }
}
