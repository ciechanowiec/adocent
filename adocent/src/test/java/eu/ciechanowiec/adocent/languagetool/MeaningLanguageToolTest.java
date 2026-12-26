package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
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

    private static final char NO_BREAK = 0xA0;

    private static final String REDUNDANCY = "EN_REDUNDANCY_REPLACE";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The final outcome differs from the interim outcome.",
            "The final outcomes differ from the interim outcomes.",
            "Final outcomes differ from interim outcomes.",
            "The final\noutcomes differ from the interim outcomes.",
            "The final   outcome differs from the interim outcome.",
            "The final" + NO_BREAK + "outcome differs from the interim outcome.",
            "The sensor has a dynamic range of ten volts.",
            "The archive holds past plans and future plans.",
            "The town in which we live in fear needs help.",
            "The grant includes an added bonus beyond the usual bonus."
        }
    )
    void preservesMeaningBearingPhrasesAcrossWhitespace(String prose, @TempDir Path root) {
        assertEquals(
            List.of(), raised(root, prose).stream()
                .filter(finding -> REDUNDANCY.equals(finding.rule().name())).toList()
        );
    }

    @Test
    void excludesTheWholeUnsupportedRedundancyPredicate() {
        assertTrue(
            LanguageToolEngine.startedFor(Language.ENGLISH).getAllActiveRules().stream()
                .noneMatch(rule -> REDUNDANCY.equals(rule.getId()))
        );
    }

    @Test
    void excludesTheActualSingleIntensifierIdentity() {
        assertEquals(
            List.of("TIRED_INTENSIFIERS[1]"), LanguageToolEngine.startedFor(Language.ENGLISH)
                .getAllRules().stream().filter(rule -> "TIRED_INTENSIFIERS".equals(rule.getId()))
                .map(Rule::getFullId).toList()
        );
        assertTrue(
            LanguageToolEngine.startedFor(Language.ENGLISH).getAllActiveRules().stream()
                .noneMatch(rule -> "TIRED_INTENSIFIERS".equals(rule.getId()))
        );
    }

    @Test
    void excludesTheSingleUnsupportedObviousnessPredicate() {
        assertEquals(
            List.of("IT_IS_OBVIOUS[1]"), LanguageToolEngine.startedFor(Language.ENGLISH)
                .getAllRules().stream().filter(rule -> "IT_IS_OBVIOUS".equals(rule.getId()))
                .map(Rule::getFullId).toList()
        );
        assertTrue(
            LanguageToolEngine.startedFor(Language.ENGLISH).getAllActiveRules().stream()
                .noneMatch(rule -> "IT_IS_OBVIOUS".equals(rule.getId()))
        );
    }

    @Test
    void excludesTheSingleUnsupportedPurposeSubstitution() {
        assertEquals(
            List.of("IN_ORDER_TO[1]"), LanguageToolEngine.startedFor(Language.ENGLISH)
                .getAllRules().stream().filter(rule -> "IN_ORDER_TO".equals(rule.getId()))
                .map(Rule::getFullId).toList()
        );
        assertTrue(
            LanguageToolEngine.startedFor(Language.ENGLISH).getAllActiveRules().stream()
                .noneMatch(rule -> "IN_ORDER_TO".equals(rule.getId()))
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
            new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed(),
            new Vocabulary(Set.of())
        ).raised();
    }
}
