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
 * The list rules exercised through their registered defaults, suppression, and JSON output.
 */
class ListFixtureTest {

    private static final Set<String> RULES = Set.of(
        "GenuineList", "NumberingDepth", "NumberedParagraphs", "ContinuationContent", "OrphanContinuation"
    );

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
        return RuleFixture.all("Structure").stream()
            .filter(fixture -> RULES.contains(fixture.ruleName()))
            .toList();
    }
}
