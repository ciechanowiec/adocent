package eu.ciechanowiec.adocent.worker;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.initialization.Initialization;
import eu.ciechanowiec.adocent.host.resource.JarVersion;
import eu.ciechanowiec.adocent.preview.FileDigests;
import eu.ciechanowiec.adocent.preview.UpdateRequest;
import eu.ciechanowiec.adocent.preview.WorkerAnswer;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PreviewStructureTest {

    @ParameterizedTest
    @CsvSource({"en, README-guideline-writing.pl.adoc", "pl, README-guideline-writing.adoc"})
    void rejectsExcludedGuidelinesLikeTheLintCommand(String language, String excluded, @TempDir Path workspace) {
        WorkerProject project = WorkerProject.initialized(workspace, "= Preview\n\nA paragraph.\n");
        project.written(
            ".adocent/adocent.yaml", "version: " + new JarVersion().reported()
                + "\nguidelines: [" + language + "]\n"
        );
        new Initialization(workspace, IsolatedAccount.configured()).performed();
        project.written(excluded, "excluded\n");
        List<String> answers = new ArrayList<>();
        new PreviewLint(
            new ProjectRepository(workspace), project.document(), IsolatedAccount.configured(), answers::add
        ).linted(project.rendered(new UpdateRequest(1, FileDigests.read(workspace, List.of(WorkerProject.DOCUMENT)))));
        WorkerAnswer.LintFailed failure = assertInstanceOf(
            WorkerAnswer.LintFailed.class, WorkerAnswer.of(answers.getFirst())
        );
        assertTrue(failure.reason().contains(excluded), failure.reason());
        assertTrue(failure.reason().contains("adocent init"), failure.reason());
    }

    @ParameterizedTest
    @ValueSource(strings = {".adocent/notes.txt", ".adocent/resources/notes.txt"})
    void rejectsTheSameExtraEntriesAsTheLintCommand(String relative, @TempDir Path workspace) {
        WorkerProject project = WorkerProject.initialized(workspace, "= Preview\n\nA paragraph.\n");
        project.written(relative, "An extra file.\n");
        List<String> answers = new ArrayList<>();
        PreviewLint lint = new PreviewLint(
            new ProjectRepository(workspace), project.document(), IsolatedAccount.configured(), answers::add
        );
        lint.linted(
            project.rendered(new UpdateRequest(1, FileDigests.read(workspace, List.of(WorkerProject.DOCUMENT))))
        );
        WorkerAnswer.LintFailed failure = assertInstanceOf(
            WorkerAnswer.LintFailed.class, WorkerAnswer.of(answers.getFirst())
        );
        assertTrue(failure.reason().contains(relative), failure.reason());
    }
}
