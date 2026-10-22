package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A unit symbol after a number read as notation rather than as a misspelled word.
 */
class UnitSymbolTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The lamp emits light at 254 nm inside the chamber.",
            "UV-B covers the band from 315&#8211;280 nm.",
            "The buffer holds 64 kB of data.",
            "The lamp emits light at 254{nbsp}nm inside the chamber.",
            // A no-break space stands before the unit.
            "The lamp emits light at 254 nm inside the chamber.",
            "The filter passes light (about 310 nm) to the sensor.",
            "The lamp emits light at 254 https://example.test/nanometre[nm] inside the chamber."
        }
    )
    void raisesNothingForAUnitAfterANumberInEnglishText(String body) {
        assertEquals(List.of(), this.flagged(Language.ENGLISH, body));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Filtr zatrzymuje cząstki o średnicy 5 µm i większe.",
            "Cząstki mają od 2&#8211;5 µm średnicy.",
            "Zmiana trwa 8 h bez przerwy.",
            "Filtr zatrzymuje cząstki o średnicy 5{nbsp}µm i większe.",
            // A no-break space stands before the unit.
            "Filtr zatrzymuje cząstki o średnicy 5 µm i większe.",
            "Filtr zatrzymuje pył (około 10 µm) przed czujnikiem.",
            "Filtr zatrzymuje cząstki o średnicy 5 https://example.test/mikrometr[µm] i większe."
        }
    )
    void raisesNothingForAUnitAfterANumberInPolishText(String body) {
        assertEquals(List.of(), this.flagged(Language.POLISH, body));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "The nm value is shown below.|nm",
            "The lamp emits light at two nm inside the chamber.|nm",
            "Open the kB column in the report.|kB",
            "The lamp emits light at 254 nmm inside the chamber.|nmm",
            "Read about the https://example.test/nanometre[nm] symbol first.|nm"
        }
    )
    void keepsTheFindingAwayFromANumberInEnglishText(String body, String word) {
        assertEquals(List.of(word), this.flagged(Language.ENGLISH, body));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Wartość µm podano poniżej.|µm",
            "Filtr zatrzymuje cząstki o średnicy pięć µm i większe.|µm",
            "Otwórz kolumnę h w raporcie.|h",
            "Filtr zatrzymuje cząstki o średnicy 5 µmm i większe.|µmm",
            "Przeczytaj o symbolu https://example.test/mikrometr[µm] najpierw.|µm"
        }
    )
    void keepsTheFindingAwayFromANumberInPolishText(String body, String word) {
        assertEquals(List.of(word), this.flagged(Language.POLISH, body));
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
        String line = text.lines().toList().get(2);
        return new LanguageToolCheck(
            new DocumentParse(repository, repository.required(file), language).parsed(), new Vocabulary(Set.of())
        ).raised().stream()
            .filter(finding -> spelling.equals(finding.rule()))
            .map(LanguageToolFinding::finding)
            .map(finding -> line.substring(finding.span().startColumn() - 1, finding.span().endColumn()))
            .toList();
    }
}
