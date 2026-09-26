package eu.ciechanowiec.adocent.rule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.Rule;
import eu.ciechanowiec.adocent.api.RuleDescriptor;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.host.CarriedResource;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * A rule written straight against the published API, in Java this build compiles rather than in text
 * a run compiles. What the API asks of a rule author is therefore held to at build time, and the
 * calling side is exercised with a rule that reached adocent without the compiler a run carries.
 */
class CustomRuleTest {

    private static final String NAME = "PartyNaming";

    private static final Path SOURCE = Path.of(".adocent/rules/PartyNaming.java");

    private static final String OBJECTED = "the client";

    private static final String MESSAGE = "Write 'the customer'.";

    @Test
    void statesWhatItChecksInItsDescriptor() {
        RuleDescriptor described = written().descriptor();
        assertEquals(RuleId.of("Project", NAME), described.id());
        assertTrue(described.appliesTo(Language.ENGLISH));
    }

    @Test
    void raisesWhatTheRuleRaised(@TempDir Path workspace) {
        Document document = parsed(workspace, prose("the client"));
        List<Finding> raised = written().findings(document);
        assertEquals(1, raised.size());
        assertEquals(MESSAGE, raised.getFirst().message());
    }

    @Test
    void raisesNothingWhenTheDocumentSaysNothingItObjectsTo(@TempDir Path workspace) {
        Document document = parsed(workspace, prose("the customer"));
        assertEquals(List.of(), written().findings(document));
    }

    @Test
    @SneakyThrows
    void compilesTheExampleRuleThatImportsOnlyTheApi(@TempDir Path workspace) {
        ClassLoader loaded = compiled(workspace, example());
        assertEquals(NAME, loaded.loadClass(NAME).getSimpleName());
    }

    @Test
    void refusesARuleThatImportsTheInternalFactsAtTheImport(@TempDir Path workspace) {
        String refusal = refused(workspace, "eu.ciechanowiec.adocent.facts.NativeFacts");
        assertTrue(
            refusal.contains(
                ".adocent/rules/PartyNaming.java:8:37: package eu.ciechanowiec.adocent.facts does not exist"
            ),
            refusal
        );
    }

    @Test
    void refusesARuleThatImportsTheDocumentParse(@TempDir Path workspace) {
        String refusal = refused(workspace, "eu.ciechanowiec.adocent.document.DocumentParse");
        assertTrue(
            refusal.contains(
                ".adocent/rules/PartyNaming.java:8:40: package eu.ciechanowiec.adocent.document does not exist"
            ),
            refusal
        );
    }

    private static String prose(String party) {
        return """
            = Title

            The delivery is accepted once %s signs it.
            """.formatted(party);
    }

    private static CustomRule written() {
        Rule rule = new PartyNaming();
        return new CustomRule(rule.descriptor(), rule, SOURCE);
    }

    private static String refused(Path workspace, String imported) {
        String source = example().replace(
            "import java.util.List;", "import %s;%nimport java.util.List;".formatted(imported)
        );
        FailedRunException refusal = assertThrows(FailedRunException.class, () -> compiled(workspace, source));
        return String.valueOf(refusal.getMessage());
    }

    private static String example() {
        return new CarriedResource("/rule/custom-rule-example.txt").text();
    }

    @SneakyThrows
    private static ClassLoader compiled(Path workspace, String source) {
        Path file = workspace.resolve(".adocent/rules").resolve(NAME + ".java");
        Files.createDirectories(file.getParent());
        Files.writeString(file, source);
        ProjectRepository repository = new ProjectRepository(workspace);
        return new RuleCompilation(repository, List.of(repository.required(file))).loaded();
    }

    @SneakyThrows
    private static Document parsed(Path workspace, CharSequence prose) {
        Path input = workspace.resolve("README.adoc");
        Files.writeString(input, prose);
        ProjectRepository repository = new ProjectRepository(workspace);
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).model();
    }

    private static final class PartyNaming implements Rule {

        @Override
        public RuleDescriptor descriptor() {
            return new RuleDescriptor(
                RuleId.of("Project", NAME),
                Set.of(Language.ENGLISH, Language.POLISH),
                "Names the other party of an agreement the way the handbook names it.",
                "One name for the other party reads as one party rather than as several.",
                OBJECTED
            );
        }

        @Override
        public List<Finding> check(Document document) {
            return document.sentences().stream()
                .filter(sentence -> sentence.wording().contains(OBJECTED))
                .map(sentence -> Finding.at(sentence, MESSAGE))
                .toList();
        }
    }
}
