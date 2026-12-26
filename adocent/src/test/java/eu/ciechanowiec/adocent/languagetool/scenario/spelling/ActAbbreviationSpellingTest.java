package eu.ciechanowiec.adocent.languagetool.scenario.spelling;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ActAbbreviationSpellingTest {

    private static final RuleId SPELLING = RuleId.of("LanguageTool", "MORFOLOGIK_RULE_PL_PL");

    @ParameterizedTest
    @ValueSource(strings = {"k.s.h.", "k.c.", "k.p.c.", "u.f.r.", "q.z.f."})
    void leavesDottedInitialsToTheDedicatedIntroductionRule(String abbreviation, @TempDir Path root) {
        assertEquals(List.of(), spellings(root, "Przepis art. 5 " + abbreviation + " określa wyjątek."));
    }

    @Test
    void keepsRealSpellingErrorsBesideAnActAbbreviation(@TempDir Path root) {
        List<LanguageToolFinding> found = spellings(root, "Przepis art. 5 k.s.h. reguluje dokkument.");
        assertEquals(1, found.size(), found.toString());
        assertEquals("Przepis art. 5 k.s.h. reguluje ".length() + 1, found.getFirst().finding().span().startColumn());
    }

    @SneakyThrows
    private static List<LanguageToolFinding> spellings(Path root, String body) {
        Path input = root.resolve("tekst.pl.adoc");
        Files.writeString(input, "= Tekst\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new LanguageToolCheck(
            new DocumentParse(repository, repository.required(input), Language.POLISH).parsed(),
            new Vocabulary(Set.of())
        ).raised().stream().filter(finding -> SPELLING.equals(finding.rule())).toList();
    }
}
