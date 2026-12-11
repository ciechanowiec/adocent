package eu.ciechanowiec.adocent.languagetool.scenario.spelling;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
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
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The English spelling rule leaving wording marked as written in another language alone.
 */
class MarkedLanguageSpellingTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The invoice header reads [.lang-pl]#Terminy płatności# above the table.",
            "Examples are _31 August 2028_ and [.lang-pl]_31 sierpnia 2028 r._.",
            "In Polish, [.lang-pl]_sekcja_ or [.lang-pl]_załącznik_ appears before the title.",
            "[.lang-pl]\nNajemca płaci czynsz do dziesiątego dnia miesiąca."
        }
    )
    void leavesMarkedPolishWordsOutOfEnglishSpelling(String body) {
        assertEquals(List.of(), this.spelling(body));
    }

    @ParameterizedTest
    @ValueSource(strings = "The header reads Terminy płatności above the table.")
    void keepsUnmarkedPolishWordsInEnglishSpelling(String body) {
        assertEquals(2, this.spelling(body).size());
    }

    @SneakyThrows
    private List<LanguageToolFinding> spelling(String body) {
        Path file = this.root.resolve("document.adoc");
        Files.writeString(file, "= Document\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return new LanguageToolCheck(
            new DocumentParse(repository, repository.required(file), Language.ENGLISH).parsed(), new Vocabulary(
                Set.of()
            )
        ).raised().stream()
            .filter(finding -> "LanguageTool.MORFOLOGIK_RULE_EN_US".equals(finding.rule().toString()))
            .toList();
    }
}
