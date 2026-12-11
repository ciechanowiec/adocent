package eu.ciechanowiec.adocent.languagetool.scenario.spelling;

import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.languagetool.LanguageToolFinding;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Spelling at the boundary between author-written wording and masked AsciiDoc markup.
 */
class SpellingMarkupTest {

    private static final String MISSPELLED = "Zzzxqq";

    private static final RuleId SPELLING = RuleId.of("LanguageTool", "MORFOLOGIK_RULE_EN_US");

    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

    @Test
    void raisesNoSpellingFindingForAWordAttachedToAFootnote(@TempDir Path workspace) {
        List<LanguageToolFinding> raised = new LanguageToolCheck(
            parsed(
                workspace,
                "= Title%n%nThe datafootnote:evidence[The supporting evidence.] was reviewed.%n"
            ),
            NOTHING
        ).raised();
        assertTrue(raised.stream().noneMatch(finding -> SPELLING.equals(finding.rule())));
    }

    @Test
    void raisesASpellingFindingForAMisspelledWordAttachedToAFootnote(@TempDir Path workspace) {
        List<LanguageToolFinding> raised = new LanguageToolCheck(
            parsed(
                workspace,
                "= Title%n%nThe %sfootnote:evidence[The supporting evidence.] was reviewed.%n"
                    .formatted(MISSPELLED)
            ),
            NOTHING
        ).raised();
        assertTrue(raised.stream().anyMatch(finding -> SPELLING.equals(finding.rule())));
    }

    @Test
    void acceptsAVocabularyWordAttachedToAFootnote(@TempDir Path workspace) {
        List<LanguageToolFinding> raised = new LanguageToolCheck(
            parsed(
                workspace,
                "= Title%n%nThe %sfootnote:evidence[The supporting evidence.] was reviewed.%n"
                    .formatted(MISSPELLED)
            ),
            new Vocabulary(Set.of(MISSPELLED))
        ).raised();
        assertTrue(raised.stream().noneMatch(finding -> SPELLING.equals(finding.rule())));
    }

    @Test
    void raisesNoSpellingFindingAcrossAReferenceAndAttachedFootnote(@TempDir Path workspace) {
        List<LanguageToolFinding> raised = new LanguageToolCheck(
            parsed(
                workspace,
                """
                    = Title

                    The xref:#pages[Test Page]footnote:evidence[The supporting evidence.] was reviewed.
                    """
            ),
            NOTHING
        ).raised();
        assertTrue(raised.stream().noneMatch(finding -> SPELLING.equals(finding.rule())));
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path workspace, String prose) {
        Path input = workspace.resolve("README.adoc");
        Files.writeString(input, prose.formatted());
        ProjectRepository repository = new ProjectRepository(workspace);
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
    }
}
