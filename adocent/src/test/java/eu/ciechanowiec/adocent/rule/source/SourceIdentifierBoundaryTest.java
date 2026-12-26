package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Identifiers copied from historical journals retain their distinguishing issue and position.
 */
class SourceIdentifierBoundaryTest {

    @ParameterizedTest
    @EnumSource(Language.class)
    void acceptsHistoricalCompositePositionsWithoutDiscardingTheirLeadingZeros(Language language, @TempDir Path root) {
        for (
            String identifier : List.of(
                "MP/1946/0270045", "MP/1946/0280045", "MP/1946/0490096", "MP/1946/0540096",
                "MP/2000/0220469", "MP/2000/0230469", "DU/2024/18", "MP/2023/100"
            )
        ) {
            assertHistoricalIdentifier(root, language, identifier);
        }
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void rejectsZeroComponentsAndLeadingZerosOutsideTheCompositeForm(Language language, @TempDir Path root) {
        for (
            String identifier : List.of(
                "MP/1946/0000045", "MP/1946/0270000", "MP/1946/027045", "MP/1946/00270045",
                "MP/2023/0100", "DU/1946/0270045", "MP/1946/0000000", "MP/1946/0",
                "MP/0194/0270045", "MP/1946/0270045/1", "mp/1946/0270045"
            )
        ) {
            assertInvalidIdentifier(root, language, identifier);
        }
    }

    private static SourceReading sourceRecord(Path root, Language language, String identifier) {
        return new LegalTestRecord(root, language).reading("Type:: Polish legal act\nELI:: " + identifier + "\n");
    }

    private static void assertHistoricalIdentifier(Path root, Language language, String identifier) {
        SourceReading reading = sourceRecord(root, language, identifier);
        assertEquals(List.of(), new FieldSchema(reading.repository()).findings(reading.parsed()), identifier);
    }

    private static void assertInvalidIdentifier(Path root, Language language, String identifier) {
        SourceReading reading = sourceRecord(root, language, identifier);
        assertEquals(1, new FieldSchema(reading.repository()).findings(reading.parsed()).size(), identifier);
    }
}
