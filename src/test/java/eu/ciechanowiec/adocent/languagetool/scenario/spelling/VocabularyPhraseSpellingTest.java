package eu.ciechanowiec.adocent.languagetool.scenario.spelling;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Spelling acceptance inside and outside an exact vocabulary phrase.
 */
class VocabularyPhraseSpellingTest {

    private static final String UNKNOWN = "Zzzxqq";

    private static final String NAME = UNKNOWN + " Product";

    private static final RuleId SPELLING = RuleId.of("LanguageTool", "MORFOLOGIK_RULE_EN_US");

    private static final Vocabulary NAMED = new Vocabulary(Set.of(NAME));

    @Test
    void acceptsAnUnknownWordInsideTheCompleteName(@TempDir Path workspace) {
        assertEquals(0, findings(workspace, "The %s arrived.".formatted(NAME)));
    }

    @Test
    void retainsTheUnknownWordOutsideTheCompleteName(@TempDir Path workspace) {
        assertEquals(1, findings(workspace, "The %s report arrived.".formatted(UNKNOWN)));
    }

    private static long findings(Path workspace, String prose) {
        return new LanguageToolCheck(parsed(workspace, prose), NAMED)
            .raised()
            .stream()
            .filter(finding -> SPELLING.equals(finding.rule()))
            .count();
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path workspace, String prose) {
        Path input = workspace.resolve("README.adoc");
        Files.writeString(input, "= Title%n%n%s%n".formatted(prose));
        ProjectRepository repository = new ProjectRepository(workspace);
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
    }
}
