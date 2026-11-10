package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.LanguageText;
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

/**
 * The ambiguous word {@code opts} stays outside the abbreviation corpus.
 *
 * <p>A text pattern cannot establish whether the word is a verb or a shortened noun. Other
 * abbreviations still receive their full-word replacements.
 */
class OptedVerbTest {

    @ParameterizedTest
    @ValueSource(
        strings = {
            "A constructor parameter opts out with the attribute `injectionStrategy = InjectionStrategy.OPTIONAL`.",
            "The user opts in to the newsletter.",
            "The service opts into tracing.",
            "The supplier opts the account out of data sharing.",
            "The supplier opts the account in to data sharing.",
            "The supplier opts it out.",
            "The supplier opts for private storage.",
            "The supplier opts instead to keep the account private.",
            "The supplier opts\nthe account out of data sharing."
        }
    )
    void leavesTheVerb(String sentence, @TempDir Path root) {
        assertEquals(List.of(), raised(root, sentence));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Pass the opts to the parser.", "The parser reads opts first.", "The opts are set."})
    void leavesNounUsesWithoutClaimingToClassifyThem(String sentence, @TempDir Path root) {
        assertEquals(List.of(), raised(root, sentence));
    }

    @Test
    void stillReportsAnEnglishAbbreviationBesideTheVerb(@TempDir Path root) {
        assertEquals(
            List.of("'config' shortens a word that prose writes out as 'configuration'"),
            raised(root, "The supplier opts for the default config.").stream().map(Finding::message).toList()
        );
    }

    @Test
    void stillReportsAPolishClipping(@TempDir Path root) {
        List<Finding> findings = new LanguageText(root, Language.POLISH).checked(
            new Abbreviations(new Vocabulary(Set.of())), "Pobierz kod z repo projektu."
        );
        assertEquals(1, findings.size());
    }

    @SneakyThrows
    private static List<Finding> raised(Path root, String sentence) {
        Path file = root.resolve("document.adoc");
        Files.writeString(file, "= Title\n\n" + sentence + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new Abbreviations(new Vocabulary(Set.of())).findings(
            new DocumentParse(repository, repository.required(file), Language.ENGLISH).parsed()
        );
    }
}
