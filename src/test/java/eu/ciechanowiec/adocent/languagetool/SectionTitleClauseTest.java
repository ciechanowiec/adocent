package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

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

/**
 * A verb inside an italic section title named after the section noun is no predicate of the
 * sentence that names the section, while unjoined clauses around and beside such titles stay
 * reported.
 */
class SectionTitleClauseTest {

    private static final String CLAUSE = "ZDANIA_ZLOZONE";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Szczegóły znajdziesz w sekcji _Co musisz przygotować_.",
            "Adres znajdziesz w sekcji _Gdzie składasz wniosek_.",
            "Termin znajdziesz w sekcji _Ile będziesz czekać_.",
            "Decyzję będziesz mieć po lekturze sekcji _Co musisz przygotować_.",
            "Wróć do sekcji _Jak złożysz wniosek_.",
            "Przeczytaj sekcję _Kto może złożyć wniosek_.",
            "Sekcja _Kto może złożyć wniosek_ opisuje warunki.",
            "Szczegóły znajdziesz w sekcji __Co musisz przygotować__.",
            "Szczegóły znajdziesz w sekcji\n_Co musisz przygotować_."
        }
    )
    void readsTheVerbOfAPolishSectionTitleAsPartOfTheTitle(String prose, @TempDir Path workspace) {
        assertEquals(List.of(), findings(workspace, prose, Language.POLISH, CLAUSE), prose);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Kupiłem wino chciałem też pić wodę.",
            "Szczegóły znajdziesz w sekcji _Terminy_ wniosek składasz osobiście.",
            "Szczegóły znajdziesz w rozdziale _Co musisz przygotować_.",
            "Szczegóły znajdziesz w sekcji _co musisz przygotować_.",
            "Szczegóły znajdziesz w sekcji pod tytułem _Co musisz przygotować_.",
            "Szczegóły znajdziesz w sekcji Co musisz przygotować.",
            "Szczegóły _znajdziesz_ tutaj wniosek składasz osobiście.",
            "Wniosek składasz osobiście będziesz czekać miesiąc.",
            "Wniosek składasz osobiście _będziesz_ czekać miesiąc.",
            "Będziesz czekać miesiąc wniosek składasz osobiście.",
            "Kliknij przycisk _Zapisz_ będziesz czekać minutę."
        }
    )
    void retainsGenuineClauseFindingsOutsideAPolishSectionTitle(String prose, @TempDir Path workspace) {
        assertFalse(findings(workspace, prose, Language.POLISH, CLAUSE).isEmpty(), prose);
    }

    @Test
    void retainsSpellingInsideAPolishSectionTitle(@TempDir Path workspace) {
        String prose = "Szczegóły znajdziesz w sekcji _Co musisz przygotowac_.";
        List<LanguageToolFinding> findings = findings(workspace, prose, Language.POLISH, "MORFOLOGIK_RULE_PL_PL");
        assertEquals(1, findings.size());
        assertEquals(prose.indexOf("przygotowac") + 1, findings.getFirst().finding().span().startColumn());
        assertEquals(List.of(), findings(workspace, prose, Language.POLISH, CLAUSE));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "You can find the details in the section _What you must prepare_.",
            "Return to the section _How you apply_.",
            "The _Who can apply_ section lists the conditions."
        }
    )
    void leavesTheEquivalentEnglishSectionTitlesUnreported(String prose, @TempDir Path workspace) {
        assertEquals(List.of(), raised(workspace, prose, Language.ENGLISH), prose);
    }

    private static List<LanguageToolFinding> findings(Path workspace, String prose, Language language, String rule) {
        return raised(workspace, prose, language).stream().filter(finding -> rule.equals(finding.rule().name()))
            .toList();
    }

    @SneakyThrows
    private static List<LanguageToolFinding> raised(Path workspace, String prose, Language language) {
        Path input = workspace.resolve(language == Language.POLISH ? "document.pl.adoc" : "document.adoc");
        Files.writeString(input, "= Dokument\n\n" + prose + "\n");
        ProjectRepository repository = new ProjectRepository(workspace);
        return new LanguageToolCheck(
            new DocumentParse(repository, repository.required(input), language).parsed(),
            new Vocabulary(Set.of())
        ).raised();
    }
}
