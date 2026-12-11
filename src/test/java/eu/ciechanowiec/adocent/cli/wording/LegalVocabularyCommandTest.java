package eu.ciechanowiec.adocent.cli.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.ProseProject;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Legal vocabulary reaches the command's spelling checks without project-specific acceptance.
 * Grammar and readability findings remain independent of a word's accepted spelling.
 */
class LegalVocabularyCommandTest {

    private static final String POLISH = """
        Subsumpcja wymaga ustalenia stanu faktycznego i normy.
        Sędzia musi subsumować ustalone fakty pod normę.
        Inkorporacja normy wymaga zmiany ustawy.
        Komplementariusz i komandytariusz podpisali umowę.
        Prokurent przekazał pismo komplementariuszowi i komandytariuszowi.
        Akcjonariusz, wspólnik i udziałowiec odebrali pisma.
        Likwidator, kurator, nadzorca i zarządca odebrali akta.
        Wierzytelność wynika z umowy. Potrącenie zmniejszyło dług.
        Przedawnienie roszczenia nastąpiło w maju.
        Nieważność umowy stwierdził sąd.
        Bezskuteczność czynności dotyczy wierzyciela.
        Wzruszalność uchwały zależy od podstawy prawnej.

        Sędzia dokonał subsumpcji i subsumował ustalone fakty pod normę.
        Sędziowie subsumują fakty pod normy.
        Autorzy pisali o inkorporacji i subsumpcjach.
        Sąd rozmawiał z komplementariuszami, komandytariuszami i prokurentami.
        Pisma trafiły do akcjonariuszy, wspólników i udziałowców.
        Sąd wysłał pisma likwidatorom, kuratorom, nadzorcom i zarządcom.
        W protokole zapisano uwagi o likwidatorach i kuratorach.
        Autor pisał o nadzorcach i zarządcach.
        Pełnomocnik zgłosił wierzytelności i zażądał potrącenia.
        Strony rozmawiały o wierzytelnościach i potrąceniach.
        Sąd rozstrzygnął o przedawnieniu i nieważności.
        Pismo dotyczy bezskuteczności czynności i wzruszalności uchwały.
        """;

    private static final String ENGLISH = """
        Subsumption requires the facts and the rule.
        The judge must subsume the established facts under the rule.
        Incorporation of the rule requires an amendment.
        The general partner and the limited partner signed the agreement.
        The proxy sent the letter to the general partner and the limited partner.
        The shareholder, partner, and equity holder received the letters.
        The liquidator, guardian, supervisor, and administrator received the files.
        The claim arises from the agreement. The offset reduced the debt.
        The limitation period expired in May.
        The court declared the agreement invalid.
        The ineffectiveness of the transaction concerns the creditor.
        The right to challenge the resolution depends on the legal basis.

        The judge performed the subsumption and subsumed the established facts under the rule.
        The judges subsume facts under rules.
        The authors wrote about incorporation and subsumptions.
        The court spoke with the general partners, limited partners, and proxies.
        The letters reached the shareholders, partners, and equity holders.
        The court sent letters to the liquidators, guardians, supervisors, and administrators.
        The minutes recorded comments on the liquidators and guardians.
        The author wrote about the supervisors and administrators.
        The representative filed the claims and requested an offset.
        The parties discussed the claims and offsets.
        The court ruled on the limitation period and invalidity.
        The letter concerns the ineffective transaction and the right to challenge the resolution.
        """;

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void acceptsLegalTermsAndInflectionsWithoutProjectVocabulary(String language, @TempDir Path root) {
        String body = "pl".equals(language) ? POLISH : ENGLISH;
        assertEquals(List.of(), spelling(root, language, body));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "en|The liquidator sent the doccument.|doccument",
            "pl|Likwidator wysłał dokkument.|dokkument",
            "en|The sharehholder signed the agreement.|sharehholder",
            "pl|Akcjonarriusz podpisał umowę.|Akcjonarriusz",
            "en|The letters reached the sharehholders.|sharehholders",
            "pl|Pisma trafiły do akcjonarriuszy.|akcjonarriuszy"
        }
    )
    void reportsMisspelledLegalTermsAndNearbyOrdinaryWords(
        String language, String body, String word, @TempDir Path root
    ) {
        List<JsonNode> findings = spelling(root, language, body);
        assertEquals(1, findings.size(), findings.toString());
        assertEquals(body.indexOf(word) + 1, findings.getFirst().get("column").asInt());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "en|The liquidator records the `doccument` field.",
            "pl|Likwidator zapisuje pole `dokkument`.",
            "en|The liquidator sent the document.",
            "pl|Likwidator wysłał dokument."
        }
    )
    void acceptsCorrectedProseAndPreservesTechnicalLiterals(String language, String body, @TempDir Path root) {
        assertEquals(List.of(), spelling(root, language, body));
    }

    @Test
    void retainsBothExcludedPolishTermsAtTheirSourceColumns(@TempDir Path root) {
        String body = "Przesłanki egzoneracyjne i ekskulpacyjne zwalniają z odpowiedzialności.";
        assertEquals(
            List.of(body.indexOf("egzoneracyjne") + 1, body.indexOf("ekskulpacyjne") + 1),
            spelling(root, "pl", body).stream().map(finding -> finding.get("column").asInt()).toList()
        );
    }

    @Test
    void acceptsThePlainPolishReplacementForTheExcludedTerms(@TempDir Path root) {
        assertEquals(
            List.of(), spelling(root, "pl", "Sąd zbadał przesłanki zwalniające z odpowiedzialności.")
        );
    }

    private static List<JsonNode> spelling(Path root, String language, String body) {
        CommandRun run = ProseProject.prepared(root);
        String file = "legal." + language + ".adoc";
        run.document(file, "= Legal\n\n" + body + "\n");
        JsonNode answer = JsonMapper.shared().readTree(run.perform("lint", file, "--json").output());
        assertEquals(
            List.of(), SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(new CarriedResource("/reference/lint-output.schema.json").text()).validate(answer)
        );
        String rule = "LanguageTool.MORFOLOGIK_RULE_" + ("pl".equals(language) ? "PL_PL" : "EN_US");
        return answer.get("findings").valueStream()
            .filter(finding -> finding.get("rule").asString().equals(rule)).toList();
    }
}
