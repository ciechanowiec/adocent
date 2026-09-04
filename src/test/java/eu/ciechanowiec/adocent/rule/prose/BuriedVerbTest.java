package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Which light verbs carrying a noun the rule objects to, and which phrases of the same words it
 * leaves alone: a noun handed its object by another word, a noun too far from the verb, and a noun
 * the mask hides.
 */
class BuriedVerbTest {

    private static final String NAME = "document.adoc";

    @Test
    void objectsToEveryBuriedVerbOfASentence(@TempDir Path root) {
        assertEquals(
            List.of(
                "'performs the resolution of' buries the verb in a noun; write the verb the noun is built from",
                "'provides notification of' buries the verb in a noun; write the verb the noun is built from"
            ),
            messages(
                root,
                "The framework performs the resolution of dependencies and provides notification of state changes."
            )
        );
    }

    @Test
    void leavesTheDirectVerbsAlone(@TempDir Path root) {
        assertEquals(
            List.of(),
            messages(root, "The framework resolves dependencies and notifies registered listeners of state changes.")
        );
    }

    @Test
    void leavesANounHandedItsObjectByAnotherWordAlone(@TempDir Path root) {
        assertEquals(List.of(), messages(root, "The framework provides notification to the listeners."));
    }

    @Test
    void objectsToANounHandedItsObjectByAboutOrFor(@TempDir Path root) {
        assertEquals(
            List.of(
                "'makes a decision about' buries the verb in a noun; write the verb the noun is built from",
                "'provides notification for' buries the verb in a noun; write the verb the noun is built from"
            ),
            messages(root, "The team makes a decision about the release and provides notification for the rollout.")
        );
    }

    @Test
    void leavesANounTooFarFromTheVerbAlone(@TempDir Path root) {
        assertEquals(
            List.of(), messages(root, "The framework performs the very slow careful resolution of dependencies.")
        );
    }

    @Test
    void leavesANounTheMaskHidesAlone(@TempDir Path root) {
        assertEquals(List.of(), messages(root, "The framework performs the `resolution` of dependencies."));
    }

    @SneakyThrows
    private static List<String> messages(Path root, String prose) {
        Path file = root.resolve(NAME);
        Files.writeString(file, "= Title%n%n%s%n".formatted(prose));
        ProjectRepository repository = new ProjectRepository(root);
        Document document = new DocumentParse(repository, repository.required(file), Language.ENGLISH).model();
        return new BuriedVerb().findings(document).stream().map(Finding::message).toList();
    }
}
