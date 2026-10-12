package eu.ciechanowiec.adocent.fixture;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs the section-reference fixtures through configuration, suppression, and JSON reporting.
 */
class SectionReferenceFixtureTest {

    @ParameterizedTest
    @MethodSource("fixtures")
    void checksTheRuleThroughTheNormalFindingPipeline(RuleFixture fixture, @TempDir Path workspace) {
        assertEquals(
            JsonMapper.shared().readTree(fixture.expected()), JsonMapper.shared().readTree(
                new FixtureRun(workspace).findings(fixture.source(), fixture.rule())
            )
        );
    }

    private static List<RuleFixture> fixtures() {
        return RuleFixture.all("Markup").stream()
            .filter(fixture -> "SectionReferenceQualifier".equals(fixture.ruleName()))
            .toList();
    }
}
