package eu.ciechanowiec.adocent.languagetool.scenario.polish;

import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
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
 * The last designation of a Polish unit reference names a provision, so the numeral rules do not read
 * it as the count of the act's name after it.
 */
class DesignationCountTest {

    private static final Set<String> NUMERAL_RULES = Set.of(
        "SKLADNIA_LICZEBNIKA", "NIEZGODNOSC_PRZYPADKU_PO_LICZEBNIKU"
    );

    @TempDir
    private Path workspace;

    /*
     * English counts no case after a numeral, so the counterpart of a Polish designation read as a
     * count is an English one read without any numeral finding.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            POLISH|Naruszono art. 32 ust. 1 i 2 Konstytucji.
            POLISH|Stosuje się art. 5 ust. 5 ustawy o podatku.
            POLISH|Przyznanie w § 7 ust. 2 pkt 6 uchwały budzi wątpliwości.
            POLISH|Według motywów 75 i 76 rozporządzenia ryzyko rośnie.
            ENGLISH|The ruling breaches Article 32(1) and (2) of the Constitution.
            ENGLISH|Article 5(5) of the act applies.
            ENGLISH|Recitals 75 and 76 of the regulation apply.
            """
    )
    void readsTheLastDesignationOfAReferenceAsNoCount(Language language, String prose) {
        List<String> rules = this.rulesOf(prose, language);
        assertTrue(rules.stream().noneMatch(NUMERAL_RULES::contains), prose + rules);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Sejm przyjął 5 ustawy w tym roku.", "W powieści autor zestawił 5 motywy i 3 wątki."}
    )
    void keepsTheNumeralRulesAfterAnOrdinaryNumber(String prose) {
        List<String> rules = this.rulesOf(prose, Language.POLISH);
        assertTrue(rules.stream().anyMatch(NUMERAL_RULES::contains), prose + rules);
    }

    private List<String> rulesOf(String prose, Language language) {
        return new LanguageToolCheck(this.parsed("= Title\n\n" + prose + "\n", language), new Vocabulary(Set.of()))
            .raised().stream().map(raised -> raised.rule().name()).toList();
    }

    @SneakyThrows
    private ParsedDocument parsed(String source, Language language) {
        Path input = this.workspace.resolve("README.adoc");
        Files.writeString(input, source);
        ProjectRepository repository = new ProjectRepository(this.workspace);
        return new DocumentParse(repository, repository.required(input), language).parsed();
    }
}
