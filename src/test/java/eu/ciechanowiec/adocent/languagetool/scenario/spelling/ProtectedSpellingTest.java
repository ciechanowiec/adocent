package eu.ciechanowiec.adocent.languagetool.scenario.spelling;

import static org.junit.jupiter.api.Assertions.assertEquals;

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

class ProtectedSpellingTest {

    private static final RuleId SPELLING = RuleId.of("LanguageTool", "MORFOLOGIK_RULE_EN_US");

    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

    @Test
    @SneakyThrows
    void preservesQuoteBlockAndEvidencedInlineSpellingWithoutHidingAuthoredWords(@TempDir Path workspace) {
        String text = """
            = Notes

            [quote]
            ____
            The colour is blue.
            ____

            The notice says "colour".

            The colour is blue.""";
        Path input = workspace.resolve("notes.adoc");
        Files.writeString(input, text);
        ProjectRepository repository = new ProjectRepository(workspace);
        ParsedDocument document = new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
        List<LanguageToolFinding> spelling = new LanguageToolCheck(document, NOTHING).raised().stream()
            .filter(finding -> finding.rule().equals(SPELLING)).toList();
        assertEquals(1, spelling.size());
        assertEquals(10, spelling.getFirst().finding().span().startLine());
    }
}
