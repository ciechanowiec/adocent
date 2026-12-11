package eu.ciechanowiec.adocent.languagetool.scenario.spelling;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.languagetool.LanguageToolFinding;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.vocabulary.VocabularyAssembly;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Synthetic names preserve their accepted spelling while ordinary spelling and grammar remain checked.
 */
class AcronymNameSpellingTest {

    private static final String POLISH_ENDING = "SKROTOWCE_BEZ_DYWIZU";

    private static final String ENGLISH_SPELLING = "MORFOLOGIK_RULE_EN_US";

    private static final String MIXED_CASE = "NIETYPOWA_KOMBINACJA_DUZYCH_I_MALYCH_LITER";

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/accepted-names/spelling.csv", numLinesToSkip = 1)
    void acceptsOnlyCompleteDeclaredSpellings(Language language, String entry, String written, int expected) {
        String body = (language == Language.POLISH ? "Test dotyczy %s." : "The sample uses %s.").formatted(written);
        String rule = language == Language.POLISH ? POLISH_ENDING : ENGLISH_SPELLING;
        List<LanguageToolFinding> raised = this.raised(language, body, new Vocabulary(Set.of(entry)));
        assertEquals(expected, raised.stream().filter(finding -> rule.equals(finding.rule().name())).count(), body);
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void keepsIndependentGrammarFindingsBesideAcceptedNames(Language language) {
        String body = language == Language.POLISH
            ? "Program QZForms działa. Kupiłem chleb chciałem też kupić mleko."
            : "The QZForms sample is ready. The the record is complete.";
        String grammar = language == Language.POLISH ? "ZDANIA_ZLOZONE" : "DT_DT";
        List<LanguageToolFinding> raised = this.raised(language, body, new Vocabulary(Set.of("QZForms")));
        assertEquals(0, raised.stream().filter(finding -> POLISH_ENDING.equals(finding.rule().name())).count());
        assertTrue(raised.stream().anyMatch(finding -> grammar.equals(finding.rule().name())), raised.toString());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void acceptsTheGlobalOperatingSystemNameWithoutAProjectEntry(Language language) {
        Vocabulary vocabulary = new Vocabulary(new VocabularyAssembly(language, Path.of("unused.txt")).embedded());
        String body = language == Language.POLISH ? "Próbka działa na macOS." : "The sample runs on macOS.";
        List<LanguageToolFinding> raised = this.raised(language, body, vocabulary);
        assertEquals(List.of(), raised);
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void leavesTheGlobalNameCaseSensitive(Language language) {
        Vocabulary vocabulary = new Vocabulary(new VocabularyAssembly(language, Path.of("unused.txt")).embedded());
        String body = language == Language.POLISH ? "Próbka działa na mAcOS." : "The sample runs on mAcOS.";
        String rule = language == Language.POLISH ? MIXED_CASE : "MAC_OS";
        List<LanguageToolFinding> raised = this.raised(language, body, vocabulary);
        assertTrue(raised.stream().anyMatch(finding -> rule.equals(finding.rule().name())), raised.toString());
    }

    @SneakyThrows
    private List<LanguageToolFinding> raised(Language language, String body, Vocabulary vocabulary) {
        Path input = this.root.resolve("names." + language.label() + ".adoc");
        Files.writeString(input, "= Names\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        ParsedDocument document = new DocumentParse(repository, repository.required(input), language).parsed();
        return new LanguageToolCheck(document, vocabulary).raised();
    }
}
