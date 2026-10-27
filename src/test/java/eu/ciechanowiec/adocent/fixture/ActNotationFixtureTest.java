package eu.ciechanowiec.adocent.fixture;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.json.JsonMapper;

/** Public act abbreviation and title-case examples retain their exact diagnostics and suppression behavior. */
class ActNotationFixtureTest {

    @ParameterizedTest
    @MethodSource("fixtures")
    void checksEveryActNotationFixture(RuleFixture fixture, @TempDir Path workspace) {
        assertEquals(
            JsonMapper.shared().readTree(fixture.expected()),
            JsonMapper.shared().readTree(new FixtureRun(workspace).findings(fixture.source(), fixture.rule()))
        );
    }

    private static List<RuleFixture> fixtures() {
        return RuleFixture.all("Polish").stream()
            .filter(
                fixture -> List.of(
                    "ActAbbreviation", "ActTypeCase", "CaseCitation", "CompanyFormAbbreviation", "LegalLatin"
                )
                    .contains(fixture.ruleName())
            )
            .toList();
    }
}
