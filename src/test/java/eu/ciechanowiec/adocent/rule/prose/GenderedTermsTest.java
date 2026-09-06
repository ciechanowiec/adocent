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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A landlord remains the party to the lease while gendered titles retain their own findings.
 */
class GenderedTermsTest {

    @ParameterizedTest
    @ValueSource(strings = {"landlord", "Landlord", "LANDLORD"})
    void acceptsTheLandlordRoleWithoutChangingItsMeaning(String role, @TempDir Path workspace) {
        assertEquals(List.of(), messages(workspace, "The %s signed the lease.".formatted(role)));
    }

    @Test
    void stillReportsAGenderedChairTitle(@TempDir Path workspace) {
        assertEquals(
            List.of("'chairman' carries a gender the role does not have, where 'chair(s)' does not"),
            messages(workspace, "The chairman opened the meeting.")
        );
    }

    @SneakyThrows
    private static List<String> messages(Path workspace, String prose) {
        Path input = workspace.resolve("agreement.adoc");
        Files.writeString(input, "= Agreement%n%n%s%n".formatted(prose));
        ProjectRepository repository = new ProjectRepository(workspace);
        Document document = new DocumentParse(repository, repository.required(input), Language.ENGLISH).model();
        return new GenderedTerms().findings(document).stream().map(Finding::message).toList();
    }
}
