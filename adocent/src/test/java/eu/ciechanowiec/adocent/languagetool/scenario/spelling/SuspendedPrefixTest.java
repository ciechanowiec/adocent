package eu.ciechanowiec.adocent.languagetool.scenario.spelling;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How the spelling check reads a prefix whose hyphen stands for the ending of the next compound.
 *
 * <p>In Polish, {@code chloro- i fluoropochodnych} writes the ending of {@code chloropochodnych}
 * once, as {@code chloro- and fluorocarbons} writes the ending of {@code chlorocarbons} in English,
 * and the prefix is no misspelling. The prefix needs a hyphen, the conjunction {@code i}, {@code lub}
 * or {@code oraz} in Polish and {@code and} or {@code or} in English, an accepted compound after it,
 * and an accepted word when it takes an ending of that compound. A prefix that is a word of its own,
 * such as {@code jedno-} in Polish or {@code pre-} in English, is accepted in both languages. A
 * misspelled prefix or compound keeps its finding in both languages.
 */
class SuspendedPrefixTest {

    private static final String POLISH_SPELLING = "MORFOLOGIK_RULE_PL_PL";

    private static final String ENGLISH_SPELLING = "MORFOLOGIK_RULE_EN_US";

    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

    @TempDir
    private Path workspace;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Badano związki chloro- i fluoropochodnych w powietrzu.",
            "Wybierz związki chloro- lub fluoropochodne do badania.",
            "Porównano gaz z chloro- oraz fluoropochodnymi w próbce.",
            "Badano link:https://example.org[chloro]- i link:https://example.org[fluoropochodnych] w powietrzu.",
            "Pokoje jedno- i dwuosobowe są wolne."
        }
    )
    void acceptsAPolishPrefixStandingForASharedEnding(String prose) {
        assertEquals(0, this.spelling(prose, Language.POLISH, POLISH_SPELLING), prose);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Labs measured chloro- and fluorocarbons in the air.",
            "Choose chloro- or fluorocarbons for the study.",
            "Labs measured link:https://example.org[chloro]- and link:https://example.org[fluorocarbons] in the air.",
            "Records of pre- and postwar trade survive.",
            "Choose single- or double-sided print."
        }
    )
    void acceptsAnEnglishPrefixStandingForASharedEnding(String prose) {
        assertEquals(0, this.spelling(prose, Language.ENGLISH, ENGLISH_SPELLING), prose);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Badano związki chlorro- i fluoropochodnych w powietrzu.|1",
            "Badano związki chloro- i fluorropochodnych w powietrzu.|2",
            "Badano związki chloro- albo fluoropochodnych w powietrzu.|1",
            "Badano związki chloro i fluoropochodnych w powietrzu.|1",
            "Badano związki chloro- i tlenu w powietrzu.|1"
        }
    )
    void reportsAPolishPrefixThatStandsForNoEnding(String prose, int found) {
        assertEquals(found, this.spelling(prose, Language.POLISH, POLISH_SPELLING), prose);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Labs measured chlro- and fluorocarbons in the air.|1",
            "Labs measured chloro- and fluorocarbbons in the air.|2",
            "Labs measured chloro- but fluorocarbons in the air.|1",
            "Labs measured chloro and fluorocarbons in the air.|1",
            "Labs measured chloro- and oxygen in the air.|1",
            "Records of pree- and postwar trade survive.|1", "Records of pre- and postwaar trade survive.|1",
            "Choose sinngle- or double-sided print.|1"
        }
    )
    void reportsAnEnglishPrefixThatStandsForNoEnding(String prose, int found) {
        assertEquals(found, this.spelling(prose, Language.ENGLISH, ENGLISH_SPELLING), prose);
    }

    private long spelling(String prose, Language language, String rule) {
        return new LanguageToolCheck(this.parsed("= Title\n\n" + prose + "\n", language), NOTHING)
            .raised().stream().filter(raised -> rule.equals(raised.rule().name())).count();
    }

    @SneakyThrows
    private ParsedDocument parsed(String source, Language language) {
        Path input = this.workspace.resolve("README.adoc");
        Files.writeString(input, source);
        ProjectRepository repository = new ProjectRepository(this.workspace);
        return new DocumentParse(repository, repository.required(input), language).parsed();
    }
}
