package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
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
 * Italic wording read by LanguageTool as a reader is shown it. The marks that open and close italics
 * are taken out before the engine reads, so a word in italics is the word itself rather than the word
 * with a mark glued to it, and every finding is still placed at the column the author wrote it at.
 */
class ItalicReadingTest {

    private static final String SPELLING = "LanguageTool.MORFOLOGIK_RULE_PL_PL";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "[[limit-dnia]]_Limit Dnia_ to kwota przyjęta przez radę.",
            "W umowie [[kaucja]]_kaucja_ jest kwotą wpłacaną jako zabezpieczenie.",
            "== _Sposoby odbioru_\n\nZespół sprawdza dokumenty."
        }
    )
    void readsWordsRatherThanTheirItalicDelimiters(String body, @TempDir Path root) {
        assertEquals(List.of(), spelling(root, body, Set.of()));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Zespół sprawdza _kaucjaa_.", "== _Sposby odbioru_"}
    )
    void keepsRealMisspellingsInsideTheSameFormatting(String body, @TempDir Path root) {
        List<LanguageToolFinding> findings = spelling(root, body, Set.of());
        assertFalse(findings.isEmpty());
        assertEquals(3, findings.getFirst().finding().span().startLine());
        assertEquals(body.indexOf('_') + 2, findings.getFirst().finding().span().startColumn());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Zespół sprawdza _kaucja.", "Zespół sprawdza kaucja_.", "Zespół sprawdza kwota_kaucja.",
            "Zespół sprawdza \\_kaucja_."}
    )
    void doesNotExcuseLiteralUnpairedOrEscapedUnderscores(String body, @TempDir Path root) {
        assertFalse(spelling(root, body, Set.of()).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Zespół sprawdza kaucjaa i _kwota_.",
            "Zespół sprawdza _kwota_ i kaucjaa.",
            "Zespół sprawdza _kwota kaucjaa limit_."
        }
    )
    void keepsMisspellingsBeforeAfterAndInsideItalicContent(String body, @TempDir Path root) {
        List<LanguageToolFinding> findings = spelling(root, body, Set.of());
        assertEquals(1, findings.size());
        assertEquals(body.indexOf("kaucjaa") + 1, findings.getFirst().finding().span().startColumn());
    }

    @Test
    void keepsDeclaredNamesAndProtectedCodeOrQuotationBoundaries(@TempDir Path root) {
        assertEquals(List.of(), spelling(root, "Zespół sprawdza _Kaucjaa_.", Set.of("Kaucjaa")));
        assertEquals(List.of(), spelling(root, "Zespół sprawdza `_kaucjaa_`.", Set.of()));
        assertEquals(List.of(), spelling(root, "____\nZespół sprawdza _kaucjaa_.\n____", Set.of()));
        assertTrue(
            spelling(root, "Zespół sprawdza _kaucjaa_.", Set.of()).stream()
                .allMatch(finding -> SPELLING.equals(finding.rule().toString()))
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Odsyłacz zapisany jako `+<<raport-roczny>>+` wyświetla _Raport roczny Muzeum Nadbrzeżnego za 2026_.",
            "Odsyłacz zapisany jako `+<<raport-roczny>>+` wyświetla __Raport roczny Muzeum Nadbrzeżnego za 2026__."
        }
    )
    void readsAnItalicNameAsTheWordsItIsWrittenWith(String body, @TempDir Path root) {
        assertEquals(List.of(), raised(root, body, "LanguageTool.ADJ_SUBST_ADJ_UNIFY"));
        assertEquals(List.of(), raised(root, body, SPELLING));
    }

    @Test
    void placesAFindingInsideItalicsAtItsWrittenColumnAfterEarlierMarks(@TempDir Path root) {
        String body = "Zespół sprawdza __kwota__, _limit_ i _wpłata kaucjaa_.";
        List<LanguageToolFinding> findings = spelling(root, body, Set.of());
        assertEquals(1, findings.size());
        assertEquals(body.indexOf("kaucjaa") + 1, findings.getFirst().finding().span().startColumn());
        assertEquals(body.indexOf("kaucjaa") + "kaucjaa".length(), findings.getFirst().finding().span().endColumn());
    }

    @Test
    void readsPunctuationAfterAnItalicPhraseAsPunctuationAfterItsWords(@TempDir Path root) {
        String body = "Zespół sprawdza _kwotę_, a potem _limit dnia_. Rada przyjmuje _wynik,_ który podaje zespół.";
        assertEquals(List.of(), raised(root, body, "LanguageTool.BRAK_SPACJI"));
        assertEquals(List.of(), raised(root, body, "LanguageTool.COMMA_PARENTHESIS_WHITESPACE"));
        assertEquals(List.of(), raised(root, body, SPELLING));
    }

    private static List<LanguageToolFinding> raised(Path root, String body, String rule) {
        return checked(root, body, Set.of()).stream()
            .filter(finding -> rule.equals(finding.rule().toString())).toList();
    }

    private static List<LanguageToolFinding> spelling(Path root, String body, Set<String> words) {
        return checked(root, body, words).stream()
            .filter(finding -> SPELLING.equals(finding.rule().toString())).toList();
    }

    @SneakyThrows
    private static List<LanguageToolFinding> checked(Path root, String body, Set<String> words) {
        Path input = root.resolve("document.pl.adoc");
        Files.writeString(input, "= Terminy\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(repository, repository.required(input), Language.POLISH).parsed();
        return new LanguageToolCheck(document, new Vocabulary(words)).raised();
    }
}
