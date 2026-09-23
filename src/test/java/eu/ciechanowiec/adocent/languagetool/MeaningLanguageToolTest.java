package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.host.ProjectRepository;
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

class MeaningLanguageToolTest {

    private static final String REDUNDANCY = "EN_REDUNDANCY_REPLACE";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The final outcome differs from the interim outcome.",
            "The final outcomes differ from the interim outcomes.",
            "Final outcomes differ from interim outcomes.",
            "The final\noutcomes differ from the interim outcomes.",
            "The final   outcome differs from the interim outcome."
        }
    )
    void leavesOnlyTheReviewedRedundancyEntriesOutsideTheVerdict(String prose, @TempDir Path root) {
        assertEquals(
            List.of(), raised(root, prose).stream()
                .filter(finding -> REDUNDANCY.equals(finding.rule().name())).toList()
        );
    }

    @Test
    @SneakyThrows
    void preservesTheSameEntryAcrossNonbreakingWhitespace(@TempDir Path root) {
        String sentence = "The final outcome differs from the interim outcome.";
        assertTrue(
            new LanguageToolEngine().startedFor(Language.ENGLISH).check(sentence).stream()
                .anyMatch(match -> REDUNDANCY.equals(match.getRule().getId()))
        );
        assertEquals(
            List.of(), raised(root, sentence).stream()
                .filter(finding -> REDUNDANCY.equals(finding.rule().name())).toList()
        );
    }

    @Test
    void retainsAnUnchangedRedundancyEntry(@TempDir Path root) {
        assertTrue(
            raised(root, "This is an added bonus.").stream()
                .anyMatch(
                    finding -> REDUNDANCY.equals(finding.rule().name())
                        && finding.finding().message().contains("added bonus")
                )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {" ", " "})
    void keepsTheOtherEntryAtItsOriginalOffsetAfterReferenceDisplay(String gap, @TempDir Path root) {
        String sentence = "The xref:#result[outcome] is the final" + gap + "outcome and an added" + gap + "bonus.";
        List<LanguageToolFinding> findings = raised(root, "[[result]]A result follows.\n\n" + sentence).stream()
            .filter(finding -> REDUNDANCY.equals(finding.rule().name())).toList();
        assertEquals(1, findings.size());
        assertTrue(findings.getFirst().finding().message().contains("added bonus"));
        assertEquals(5, findings.getFirst().finding().span().startLine());
        assertEquals(sentence.indexOf("added" + gap + "bonus") + 1, findings.getFirst().finding().span().startColumn());
    }

    @Test
    void excludesTheActualSingleIntensifierIdentity() {
        assertEquals(
            List.of("TIRED_INTENSIFIERS[1]"), new LanguageToolEngine().startedFor(Language.ENGLISH)
                .getAllRules().stream().filter(rule -> "TIRED_INTENSIFIERS".equals(rule.getId()))
                .map(Rule::getFullId).toList()
        );
        assertTrue(
            new LanguageToolEngine().startedFor(Language.ENGLISH).getAllActiveRules().stream()
                .noneMatch(rule -> "TIRED_INTENSIFIERS".equals(rule.getId()))
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"Really Simple Security is really thorough.", "The outer wall is severely damaged."})
    void doesNotInventANecessityVerdictFromTheToken(String prose, @TempDir Path root) {
        assertTrue(
            raised(root, prose).stream()
                .noneMatch(finding -> "TIRED_INTENSIFIERS".equals(finding.rule().name()))
        );
    }

    @SneakyThrows
    private static List<LanguageToolFinding> raised(Path root, String prose) {
        Path input = root.resolve("notes.adoc");
        Files.writeString(input, "= Notes\n\n" + prose + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new LanguageToolCheck(
            new DocumentParse(repository, repository.required(input), Language.ENGLISH).model(),
            new Vocabulary(Set.of())
        ).raised();
    }
}
