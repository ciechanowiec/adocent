package eu.ciechanowiec.adocent.fixture;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.json.JsonMapper;

/**
 * Exercises date ownership, suppression, and range preservation through the finding pipeline.
 */
class DateFixtureTest {

    @ParameterizedTest
    @MethodSource("fixtures")
    void runsTheDateFixtures(RuleFixture fixture, @TempDir Path workspace) {
        assertEquals(
            JsonMapper.shared().readTree(fixture.expected()), JsonMapper.shared().readTree(
                new FixtureRun(workspace).findings(fixture.source(), fixture.rule())
            )
        );
    }

    private static List<RuleFixture> fixtures() {
        return Stream.concat(RuleFixture.all("Convention").stream(), RuleFixture.all("Source").stream())
            .filter(fixture -> Set.of("DateFormat", "Ranges", "FieldSchema").contains(fixture.ruleName()))
            .toList();
    }
}
