package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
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

class ItalicSpellingTest {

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
        assertEquals(body.indexOf('_') + 1, findings.getFirst().finding().span().startColumn());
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
                .allMatch(finding -> "LanguageTool.MORFOLOGIK_RULE_PL_PL".equals(finding.rule().toString()))
        );
    }

    @SneakyThrows
    private static List<LanguageToolFinding> spelling(Path root, String body, Set<String> words) {
        Path input = root.resolve("document.pl.adoc");
        Files.writeString(input, "= Terminy\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(repository, repository.required(input), Language.POLISH).parsed();
        return new LanguageToolCheck(document, new Vocabulary(words)).raised().stream()
            .filter(finding -> "LanguageTool.MORFOLOGIK_RULE_PL_PL".equals(finding.rule().toString())).toList();
    }
}
