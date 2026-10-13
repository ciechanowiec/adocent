package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
        assertEquals(List.of(), this.findings(language, body), body);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/languagetool/named-enumeration/failing.csv", numLinesToSkip = 1)
    void retainsOtherCommaFindingsAtTheirOriginalColumns(Language language, String body, String rejected) {
        List<LanguageToolFinding> findings = this.findings(language, body);
        assertEquals(1, findings.size(), findings.toString());
        LanguageToolFinding finding = findings.getFirst();
        int start = body.indexOf(rejected);
        assertEquals(start + 1, finding.finding().span().startColumn());
        assertEquals(start + rejected.length(), finding.finding().span().endColumn());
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

    @SneakyThrows
    private List<LanguageToolFinding> findings(Language language, String body) {
        Path input = this.root.resolve("lists." + language.label() + ".adoc");
        Files.writeString(input, "= Lists\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        ParsedDocument parsed = new DocumentParse(repository, repository.required(input), language).parsed();
        String rule = language == Language.POLISH ? "POZA_TYM" : "UNNECESSARY_COMMA";
        return new LanguageToolCheck(parsed, new Vocabulary(Set.of())).raised().stream()
            .filter(finding -> rule.equals(finding.rule().name())).toList();
    }
}
