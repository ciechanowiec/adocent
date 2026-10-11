package eu.ciechanowiec.adocent.worker;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.preview.FileStates;
import eu.ciechanowiec.adocent.preview.UpdateRequest;
import eu.ciechanowiec.adocent.preview.WorkerAnswer;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PreviewStructureTest {

    @ParameterizedTest
    @ValueSource(strings = {".adocent/notes.txt", ".adocent/resources/notes.txt"})
    void rejectsTheSameExtraEntriesAsTheLintCommand(String relative, @TempDir Path workspace) {
        WorkerProject project = WorkerProject.initialized(workspace, "= Preview\n\nA paragraph.\n");
        project.written(relative, "An extra file.\n");
        List<String> answers = new ArrayList<>();
        PreviewLint lint = new PreviewLint(
            new ProjectRepository(workspace), project.document(), IsolatedAccount.configured(), answers::add
        );
        lint.linted(new UpdateRequest(1, FileStates.read(workspace, List.of(WorkerProject.DOCUMENT))));
        WorkerAnswer.LintFailed failure = assertInstanceOf(
            WorkerAnswer.LintFailed.class, WorkerAnswer.of(answers.getFirst())
        );
        assertTrue(failure.reason().contains(relative), failure.reason());
    }
}
