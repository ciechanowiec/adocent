package eu.ciechanowiec.adocent.rule.prose.voice;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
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
 * A landlord remains the party to the lease, and role labels retain their potentially relevant identity.
 */
class GenderedTermsTest {

    @ParameterizedTest
    @ValueSource(strings = {"landlord", "Landlord", "LANDLORD"})
    void acceptsTheLandlordRoleWithoutChangingItsMeaning(String role, @TempDir Path workspace) {
        assertEquals(List.of(), messages(workspace, "The %s signed the lease.".formatted(role)));
    }

    @Test
    void preservesTheChairTitleWithoutAssumingItsIdentityIsIrrelevant(@TempDir Path workspace) {
        assertEquals(
            List.of(),
            messages(workspace, "The chairman opened the meeting.")
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The alumnus left school without graduating.", "The alumni left school without graduating.",
            "The fireman feeds coal into the boiler and never fights fires.",
            "The serviceman is a sailor aboard a naval ship.",
            "The study compares each woman doctor with a male doctor.",
            "The study compares women with men. Each woman scientist belongs to the first group.",
            "The record lists adult men and girls under ten."
        }
    )
    void preservesQualificationsActualRolesAndRelevantIdentity(String sentence, @TempDir Path workspace) {
        assertEquals(List.of(), messages(workspace, sentence));
    }

    @SneakyThrows
    private static List<String> messages(Path workspace, String prose) {
        Path input = workspace.resolve("agreement.adoc");
        Files.writeString(input, "= Agreement%n%n%s%n".formatted(prose));
        ProjectRepository repository = new ProjectRepository(workspace);
        ParsedDocument document = new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
        return new GenderedTerms().findings(document).stream().map(Finding::message).toList();
    }
}
