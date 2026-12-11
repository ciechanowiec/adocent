package eu.ciechanowiec.adocent.languagetool.scenario.spelling;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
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
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A misspelling read the same whether its word is written plain, emphasized or quoted.
 *
 * <p>The reader is shown the same word in each form, so the spelling rule objects to it in each. A
 * quotation that a source the document holds contains exactly keeps the spelling of that source.
 */
class EmphasizedSpellingTest {

    private static final String QUOTED_SOURCE = """
        [quote]
        ____
        The team will recieve the files on Monday.
        ____

        """;

    private static final String CYTOWANE_ZRODLO = """
        [quote]
        ____
        Zespół musi wziąść pliki w poniedziałek.
        ____

        """;

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The team will recieve the files on Monday.",
            "The team will _recieve_ the files on Monday.",
            "The team will *recieve* the files on Monday.",
            "The team will **recieve** the files on Monday.",
            "The note says \"`the team will recieve the files`\" on Monday.",
            "The note says '`the team will recieve the files`' on Monday.",
            QUOTED_SOURCE + "The note says \"`the team will recieve the files`\" on Tuesday."
        }
    )
    void reportsAnEnglishMisspellingInEveryForm(String body) {
        assertEquals(List.of("recieve"), this.flagged(Language.ENGLISH, body));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The team will receive the files on Monday.",
            "The note says \"`the team will receive the files`\" on Monday.",
            "The form names the `recieve` field.",
            QUOTED_SOURCE + "The board repeats \"`The team will recieve the files on Monday`\" in its summary."
        }
    )
    void keepsAnEnglishSpellingOutsideTheAuthorsWording(String body) {
        assertEquals(List.of(), this.flagged(Language.ENGLISH, body));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Zespół musi wziąść pliki w poniedziałek.",
            "Zespół musi _wziąść_ pliki w poniedziałek.",
            "Zespół musi *wziąść* pliki w poniedziałek.",
            "Zespół musi **wziąść** pliki w poniedziałek.",
            "Notatka mówi \"`zespół musi wziąść pliki`\" w poniedziałek.",
            "Notatka mówi '`zespół musi wziąść pliki`' w poniedziałek.",
            CYTOWANE_ZRODLO + "Notatka mówi \"`zespół musi wziąść pliki`\" we wtorek."
        }
    )
    void reportsAPolishMisspellingInEveryForm(String body) {
        assertEquals(List.of("wziąść"), this.flagged(Language.POLISH, body));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Zespół musi wziąć pliki w poniedziałek.",
            "Notatka mówi \"`zespół musi wziąć pliki`\" w poniedziałek.",
            "Formularz nazywa pole `wziąść`.",
            CYTOWANE_ZRODLO + "Zarząd powtarza \"`Zespół musi wziąść pliki w poniedziałek`\" w podsumowaniu."
        }
    )
    void keepsAPolishSpellingOutsideTheAuthorsWording(String body) {
        assertEquals(List.of(), this.flagged(Language.POLISH, body));
    }

    @SneakyThrows
    private List<String> flagged(Language language, String body) {
        Path file = this.root.resolve("document.adoc");
        String text = (language == Language.POLISH ? "= Dokument" : "= Document") + "\n\n" + body + "\n";
        Files.writeString(file, text);
        ProjectRepository repository = new ProjectRepository(this.root);
        RuleId spelling = RuleId.of(
            "LanguageTool", language == Language.POLISH ? "MORFOLOGIK_RULE_PL_PL" : "MORFOLOGIK_RULE_EN_US"
        );
        List<String> lines = text.lines().toList();
        return new LanguageToolCheck(
            new DocumentParse(repository, repository.required(file), language).parsed(), new Vocabulary(Set.of())
        ).raised().stream()
            .filter(finding -> spelling.equals(finding.rule()))
            .map(LanguageToolFinding::finding)
            .map(finding -> covered(lines, finding))
            .toList();
    }

    private static String covered(List<String> lines, Finding finding) {
        return lines.get(finding.span().startLine() - 1)
            .substring(finding.span().startColumn() - 1, finding.span().endColumn());
    }
}
