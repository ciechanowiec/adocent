package eu.ciechanowiec.adocent.languagetool.scenario.spelling;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.languagetool.LanguageToolFinding;
import eu.ciechanowiec.adocent.rule.wording.AcronymExpansions;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AcronymSpellingTest {

    private static final RuleId SPELLING = RuleId.of("LanguageTool", "MORFOLOGIK_RULE_EN_US");

    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

    @Test
    void raisesNoFindingForAnAcronymTheDocumentExpands(@TempDir Path workspace) {
        List<LanguageToolFinding> raised = new LanguageToolCheck(
            parsed(
                workspace,
                """
                    = Title

                    The QUIC protocol carries requests.

                    Quick UDP Internet Connections (QUIC) names the protocol.
                    """
            ),
            NOTHING
        ).raised();
        assertTrue(raised.stream().noneMatch(finding -> SPELLING.equals(finding.rule())));
    }

    @Test
    void leavesAnAcronymTheDocumentDoesNotExpandToTheAcronymCheck(@TempDir Path workspace) {
        List<LanguageToolFinding> raised = new LanguageToolCheck(
            parsed(workspace, "= Title%n%nThe QUIC protocol carries requests.%n"), NOTHING
        ).raised();
        assertTrue(raised.stream().noneMatch(finding -> SPELLING.equals(finding.rule())));
    }

    @Test
    void acceptsAnAcronymExpandedInLowercaseWording(@TempDir Path workspace) {
        List<LanguageToolFinding> raised = new LanguageToolCheck(
            parsed(workspace, "= Title%n%nThe quiet uniform input channel (QUIC) receives a request.%n"),
            NOTHING
        ).raised();
        assertTrue(raised.stream().noneMatch(finding -> SPELLING.equals(finding.rule())));
    }

    @Test
    void givesTheExplicitPluralAndItsStemTheSameSpellingPermission(@TempDir Path workspace) {
        assertEquals(
            Set.of("CSO", "CSOs"), AcronymExpansions.of(
                parsed(workspace, "= Title%n%nThe civil society organizations (CSOs) met.%n")
            ).terms()
        );
    }

    @Test
    void acceptsTheWrappedExpansionAtItsNativeOwner(@TempDir Path workspace) {
        assertEquals(
            Set.of("QUIC", "QUICs"), AcronymExpansions.of(
                parsed(workspace, "= Title%n%nThe quiet uniform%ninput channel (QUIC) works.%n")
            ).terms()
        );
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path workspace, String prose) {
        Path input = workspace.resolve("README.adoc");
        Files.writeString(input, prose.formatted());
        ProjectRepository repository = new ProjectRepository(workspace);
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
    }
}
