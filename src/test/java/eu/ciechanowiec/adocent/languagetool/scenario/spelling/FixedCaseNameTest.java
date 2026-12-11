package eu.ciechanowiec.adocent.languagetool.scenario.spelling;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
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
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * How the Polish case rule reads a name whose case the vocabulary fixes.
 *
 * <p>The vocabulary fixes the case of AsciiDoc, so that spelling reads as a name. Another case of the
 * same word is not the fixed spelling and stays a likely typing slip.
 */
class FixedCaseNameTest {

    private static final String RULE = "LanguageTool.NIETYPOWA_KOMBINACJA_DUZYCH_I_MALYCH_LITER";

    @ParameterizedTest
    @CsvSource({"AsciiDoc, 0", "AsciiDOC, 1"})
    void readsOnlyTheFixedCaseOfAWordAsAName(String written, int expected, @TempDir Path root) {
        assertEquals(expected, mixedCase(root, "Dokument jest napisany w %s.".formatted(written)).size(), written);
    }

    @SneakyThrows
    private static List<LanguageToolFinding> mixedCase(Path root, String body) {
        Path input = root.resolve("document.pl.adoc");
        Files.writeString(input, "= Dokument\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(repository, repository.required(input), Language.POLISH).parsed();
        return new LanguageToolCheck(document, new Vocabulary(Set.of("AsciiDoc"))).raised().stream()
            .filter(finding -> RULE.equals(finding.rule().toString()))
            .toList();
    }
}
