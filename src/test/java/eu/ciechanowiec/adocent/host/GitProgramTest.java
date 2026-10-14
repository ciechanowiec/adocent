package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GitProgramTest {

    private static final String FAILURE = "Reading the revision failed";

    private static final int OBJECT_NAME_LENGTH = 40;

    @Test
    void namesAMissingProgramAsGitUnavailable(@TempDir Path workspace) {
        GitProgram missing = new GitProgram("adocent-no-such-git", Map.of());
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> missing.verifiedAvailable(workspace)
        );
        assertTrue(String.valueOf(failure.getMessage()).contains("Install Git"));
    }

    @Test
    void reportsARefusalWithTheSentenceItWasGivenAndWhatGitSaid(@TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        GitProgram git = IsolatedAccount.configured().git();
        FailedRunException failure = assertThrows(
            FailedRunException.class,
            () -> git.required(workspace, FAILURE, List.of("rev-parse", "--verify", "no-such-revision"))
        );
        String diagnostic = Optional.ofNullable(failure.getMessage()).orElse("");
        assertTrue(diagnostic.startsWith(FAILURE + ": "), diagnostic);
        assertTrue(diagnostic.contains("fatal"), diagnostic);
    }

    @Test
    void givesGitWhatItReadsOnStandardInput(@TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        GitReply reply = IsolatedAccount.configured().git()
            .answer(workspace, List.of("hash-object", "--stdin"), "adocent\n");
        assertEquals(0, reply.code());
        assertEquals(OBJECT_NAME_LENGTH, reply.output().strip().length());
    }
}
