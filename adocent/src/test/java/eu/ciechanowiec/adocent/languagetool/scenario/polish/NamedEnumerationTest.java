package eu.ciechanowiec.adocent.languagetool.scenario.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.languagetool.polish.NamedEnumeration;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.languagetool.JLanguageTool;
import org.languagetool.Languages;
import org.languagetool.rules.RuleMatch;

/**
 * Synthetic named lists preserve their separators and independent comma errors in both languages.
 */
class NamedEnumerationTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/named-enumeration/passing.csv", numLinesToSkip = 1)
    void acceptsCommasSeparatingNamesUnderAPluralHead(Language language, String body) {
        assertEquals(List.of(), this.check().findings(language, body), body);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/named-enumeration/failing.csv", numLinesToSkip = 1)
    void retainsOtherCommaFindingsAtTheirOriginalColumns(Language language, String body, String rejected) {
        this.check().assertSingleAt(language, body, rejected);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Oprócz urządzenia `Alfa`, `Beta` i `Gamma` pozostają dostępne.",
            "Oprócz zorblów `inbox`, `drafts` i `archive` aplikacja tworzy katalog roboczy.",
            "Oprócz bardzo `inbox`, `drafts` i `archive` aplikacja tworzy katalog roboczy.",
            "Oprócz katalogów `inbox`, `drafts` aplikacja tworzy katalog roboczy.",
            "Oprócz katalogów `inbox`, `drafts` dlatego `archive` aplikacja tworzy katalog roboczy.",
            "Oprócz katalogów `inbox`, `drafts` i `archive aplikacja tworzy katalog roboczy.",
            "Oprócz katalogów \\`inbox`, `drafts` i `archive` aplikacja tworzy katalog roboczy.",
            "Oprócz katalogów `a,b`, `c` i `d` aplikacja tworzy katalog roboczy."
        }
    )
    @SneakyThrows
    void requiresAProvenPluralHeadAndACompleteEnumerationAroundTheReportedComma(String body) {
        JLanguageTool engine = new JLanguageTool(Languages.getLanguageForShortCode("pl"));
        List<RuleMatch> matches = engine.check(body).stream()
            .filter(match -> "POZA_TYM".equals(match.getRule().getId())).toList();
        assertEquals(1, matches.size(), body);
        assertEquals(matches, matches.stream().filter(NamedEnumeration::keeps).toList(), body);
    }

    private SingleRuleCheck check() {
        return new SingleRuleCheck(this.root, "Lists", "POZA_TYM", "UNNECESSARY_COMMA");
    }
}
