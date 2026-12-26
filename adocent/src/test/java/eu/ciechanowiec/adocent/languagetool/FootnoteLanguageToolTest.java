package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FootnoteLanguageToolTest {

    private static final RuleId COMMA_SPACING = RuleId.of(
        "LanguageTool", "COMMA_PARENTHESIS_WHITESPACE"
    );

    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

    @Test
    void raisesNoCommaSpacingFindingAtAValidFootnoteBoundary(@TempDir Path workspace) {
        List<LanguageToolFinding> raised = new LanguageToolCheck(
            parsed(
                workspace,
                "= Title%n%nThe report arrived,footnote:source[See the source.] and work began.%n"
            ),
            NOTHING
        ).raised();
        assertTrue(raised.stream().noneMatch(finding -> COMMA_SPACING.equals(finding.rule())));
    }

    @Test
    void raisesACommaSpacingFindingWhenNoSpaceFollowsTheFootnote(@TempDir Path workspace) {
        List<LanguageToolFinding> raised = new LanguageToolCheck(
            parsed(
                workspace,
                "= Title%n%nThe report arrived,footnote:source[See the source.]and work began.%n"
            ),
            NOTHING
        ).raised();
        assertTrue(raised.stream().anyMatch(finding -> COMMA_SPACING.equals(finding.rule())));
    }

    @Test
    void raisesNoCommaSpacingFindingWhenTheFootnoteEscapesAClosingBracket(@TempDir Path workspace) {
        List<LanguageToolFinding> raised = new LanguageToolCheck(
            parsed(
                workspace,
                "= Title%n%nThe report arrived,footnote:source[auth.php: "
                    + "\"+$_SESSION['attempts'\\] = 1;+\".] and work began.%n"
            ),
            NOTHING
        ).raised();
        assertTrue(raised.stream().noneMatch(finding -> COMMA_SPACING.equals(finding.rule())));
    }

    @Test
    void raisesNoCommaSpacingFindingAtAdjacentFootnotes(@TempDir Path workspace) {
        List<LanguageToolFinding> raised = new LanguageToolCheck(
            parsed(
                workspace,
                "= Title%n%nThe report arrived,footnote:one[First source.]"
                    + "footnote:two[Second source.] and work began.%n"
            ),
            NOTHING
        ).raised();
        assertTrue(raised.stream().noneMatch(finding -> COMMA_SPACING.equals(finding.rule())));
    }

    @Test
    void keepsACommaSpacingFindingBeforeAValidFootnote(@TempDir Path workspace) {
        List<LanguageToolFinding> raised = new LanguageToolCheck(
            parsed(
                workspace,
                "= Title%n%nThe report arrived,and work began,"
                    + "footnote:source[See the source.] while review continued.%n"
            ),
            NOTHING
        ).raised();
        assertTrue(raised.stream().anyMatch(finding -> COMMA_SPACING.equals(finding.rule())));
    }

    @Test
    void keepsACommaSpacingFindingAfterAValidFootnote(@TempDir Path workspace) {
        List<LanguageToolFinding> raised = new LanguageToolCheck(
            parsed(
                workspace,
                "= Title%n%nThe report arrived,footnote:source[See the source.] and review ended,and work began.%n"
            ),
            NOTHING
        ).raised();
        assertTrue(raised.stream().anyMatch(finding -> COMMA_SPACING.equals(finding.rule())));
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path workspace, String prose) {
        Path input = workspace.resolve("README.adoc");
        Files.writeString(input, prose.formatted());
        ProjectRepository repository = new ProjectRepository(workspace);
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
    }
}
