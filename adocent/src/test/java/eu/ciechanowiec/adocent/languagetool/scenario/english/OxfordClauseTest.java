package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCatalog;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.languagetool.LanguageToolEngine;
import eu.ciechanowiec.adocent.languagetool.LanguageToolFinding;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.languagetool.rules.Rule;

class OxfordClauseTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "OXFORD_NEW_CLAUSE");

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The branding sets the logo, colors, background image, and header and footer styles"
                + " to those of the Website.",
            "The branding sets the logo, colors, background image, and styles for the header and footer"
                + " to those of the Website.",
            "The theme sets the icons, colors, background image, and header and footer styles for the page."
        }
    )
    void leavesCoordinatedModifiersInsideTheFinalListItem(String sentence, @TempDir Path root) {
        assertEquals(0, new EnglishFindings(root, RULE).count(sentence));
    }

    @Test
    void excludesOnlyTheUnfinishedPatternBeforeMatching() {
        assertEquals(
            List.of("OXFORD_NEW_CLAUSE[1]"),
            LanguageToolEngine.startedFor(Language.ENGLISH).getAllActiveRules().stream()
                .filter(rule -> RULE.name().equals(rule.getId())).map(Rule::getFullId).toList()
        );
        LanguageToolCatalog catalog = new LanguageToolCatalog(Language.ENGLISH);
        assertTrue(catalog.rule(RULE.name()).isPresent());
        assertTrue(catalog.available().contains(RULE));
    }

    @Test
    @SneakyThrows
    void preservesTheRetainedPatternsSuggestionAndExactSpan(@TempDir Path root) {
        String sentence = "The export contains documents, images, and videos and this is sufficient for the review.";
        Path input = root.resolve("README.adoc");
        Files.writeString(input, "= Title\n\n" + sentence);
        ProjectRepository repository = new ProjectRepository(root);
        List<Finding> findings = new LanguageToolCheck(
            new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed(),
            new Vocabulary(Set.of())
        ).raised().stream().filter(finding -> RULE.equals(finding.rule())).map(LanguageToolFinding::finding).toList();
        assertEquals(1, findings.size());
        Finding finding = findings.getFirst();
        assertEquals("videos,", finding.replacement().orElseThrow());
        assertEquals(sentence.indexOf("videos") + 1, finding.span().startColumn());
        assertEquals(sentence.indexOf("videos") + "videos".length(), finding.span().endColumn());
    }
}
