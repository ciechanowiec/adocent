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
        assertEquals(List.of(), polish(workspace, prose, CLAUSE), prose);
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
        assertFalse(polish(workspace, prose, CLAUSE).isEmpty(), prose);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Status wniosku można sprawdzić w sekcji _Co musisz zrobić_.",
            "Status wniosku trzeba sprawdzić w sekcji _Zarządzaj adresami_.",
            "Termin można sprawdzić w sekcji _Ile będziesz czekać_.",
            "Termin trzeba sprawdzić w sekcji _Ile będziesz czekać_.",
            "Szczegóły warto sprawdzić w sekcji _Co musisz zrobić_.",
            "Można przeczytać sekcję _Kto może złożyć wniosek_.",
            "Trzeba przeczytać sekcję _Kto może złożyć wniosek_."
        }
    )
    void readsTheVerbOfAPolishSectionTitleAfterAnImpersonalPredicate(String prose, @TempDir Path workspace) {
        assertEquals(List.of(), polish(workspace, prose, CLAUSE), prose);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Można złożyć wniosek osobiście trzeba jednak mieć dowód.",
            "Status można sprawdzić w sekcji _Terminy_ wniosek składasz osobiście.",
            "Status trzeba sprawdzić w sekcji _Terminy_ wniosek składasz osobiście.",
            "Trzeba kupić wino można przeczytać sekcję _Co musisz zrobić_.",
            "Można kupić wino trzeba przeczytać sekcję _Co musisz zrobić_.",
            "Status można sprawdzić w rozdziale _Co musisz zrobić_.",
            "Status trzeba sprawdzić w sekcji _co musisz zrobić_.",
            "Status można sprawdzić w sekcji Co musisz zrobić."
        }
    )
    void retainsGenuineClauseFindingsBesideAnImpersonalPredicate(String prose, @TempDir Path workspace) {
        assertFalse(polish(workspace, prose, CLAUSE).isEmpty(), prose);
    }

    @Test
    void retainsSpellingInsideAPolishSectionTitleAfterAnImpersonalPredicate(@TempDir Path workspace) {
        String prose = "Status można sprawdzić w sekcji _Co musisz zrobic_.";
        List<LanguageToolFinding> findings = polish(workspace, prose, "MORFOLOGIK_RULE_PL_PL");
        assertEquals(1, findings.size());
        assertEquals(prose.indexOf("zrobic") + 1, findings.getFirst().finding().span().startColumn());
        assertEquals(List.of(), polish(workspace, prose, CLAUSE));
    }

    @Test
    void retainsSpellingInsideAPolishSectionTitle(@TempDir Path workspace) {
        String prose = "Szczegóły znajdziesz w sekcji _Co musisz przygotowac_.";
        List<LanguageToolFinding> findings = polish(workspace, prose, "MORFOLOGIK_RULE_PL_PL");
        assertEquals(1, findings.size());
        assertEquals(prose.indexOf("przygotowac") + 1, findings.getFirst().finding().span().startColumn());
        assertEquals(List.of(), polish(workspace, prose, CLAUSE));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "You can find the details in the section _What you must prepare_.",
            "Return to the section _How you apply_.",
            "The _Who can apply_ section lists the conditions.",
            "You can check the status in the section _What you must do_.",
            "You need to check the date in the section _How long you will wait_.",
            "You can read the section _Who can apply_."
        }
    )
    void leavesTheEquivalentEnglishSectionTitlesUnreported(String prose, @TempDir Path workspace) {
        assertEquals(List.of(), raised(workspace, prose, Language.ENGLISH), prose);
    }

    private static List<LanguageToolFinding> polish(Path workspace, String prose, String rule) {
        return raised(workspace, prose, Language.POLISH).stream().filter(finding -> rule.equals(finding.rule().name()))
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
