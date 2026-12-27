package eu.ciechanowiec.adocent.host.initialization;

import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.HostAccount;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.synchronization.Synchronization;
import java.nio.file.Path;
import lombok.experimental.UtilityClass;
import org.junit.jupiter.api.function.Executable;

/*
 * What the tests of the guarded files ask of a project.
 */
@UtilityClass
final class GuardedProject {

    static final HostAccount ACCOUNT = IsolatedAccount.configured();

    static Synchronization initialized(Path workspace) {
        return new Initialization(workspace, ACCOUNT).performed();
    }

    static GuardedFiles at(Path workspace) {
        return new GuardedFiles(new ProjectRepository(workspace), ACCOUNT.git());
    }

    static Synchronization.Change change(Synchronization synchronization, Path file) {
        return synchronization.files().stream().filter(entry -> entry.path().equals(file)).findFirst().orElseThrow()
            .change();
    }

    static String refusal(Executable run) {
        return String.valueOf(assertThrows(FailedRunException.class, run).getMessage());
    }
}
