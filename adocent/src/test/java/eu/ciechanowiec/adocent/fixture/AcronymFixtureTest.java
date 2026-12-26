package eu.ciechanowiec.adocent.fixture;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.json.JsonMapper;

/**
 * Acronym fixtures checked through the ordinary finding and source-location pipeline.
 */
class AcronymFixtureTest {

    @ParameterizedTest
    @MethodSource("fixtures")
    void reportsOnlyUnintroducedAcronyms(RuleFixture fixture, @TempDir Path workspace) {
        assertEquals(
            JsonMapper.shared().readTree(fixture.expected()),
            JsonMapper.shared().readTree(new FixtureRun(workspace).findings(fixture.source(), fixture.rule())),
            fixture.toString()
        );
    }

    private static List<RuleFixture> fixtures() {
        return RuleFixture.all("Terminology").stream()
            .filter(fixture -> "Acronyms".equals(fixture.ruleName())).toList();
    }
}
