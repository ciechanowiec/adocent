package eu.ciechanowiec.adocent.fixture;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.json.JsonMapper;

/**
 * Citation scope fixtures preserve both languages, finding locations and supported suppressions.
 */
class CitationScopeFixtureTest {

    @ParameterizedTest
    @MethodSource("fixtures")
    void preservesCitationScopeFixtureFindings(RuleFixture fixture, @TempDir Path workspace) {
        assertEquals(
            JsonMapper.shared().readTree(fixture.expected()),
            JsonMapper.shared().readTree(new FixtureRun(workspace).findings(fixture.source(), fixture.rule()))
        );
    }

    private static List<RuleFixture> fixtures() {
        return RuleFixture.all("Citation").stream()
            .filter(fixture -> Set.of("InferencePrefix", "Overreach").contains(fixture.ruleName()))
            .toList();
    }
}
