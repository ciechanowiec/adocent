package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * An item of a series read as the subject of the item before it. A sentence naming several parties
 * writes them as a series, and a mass noun among them is read as a subject the next item has to
 * agree with, though the verb they share stands after the last of them. The comma opening the item
 * and the conjunction closing the series prove the structure, and wording carrying neither keeps its
 * finding.
 */
class CoordinatedSeriesTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "AGREEMENT_SENT_START");

    private static final String SERIES
        = "The body becomes the reference when fans, media, teams, and customers use its authority.";

    @Test
    void omitsAnItemOfACoordinatedSeries(@TempDir Path workspace) {
        assertEquals(0, new EnglishFindings(workspace, RULE).count(SERIES));
    }

    @Test
    void omitsThatItemInALongerSeries(@TempDir Path workspace) {
        assertEquals(
            0,
            new EnglishFindings(workspace, RULE).count(
                "The body becomes the reference when fans, media, teams, federations, officials,"
                    + " partners, and customers use its authority."
            )
        );
    }

    @Test
    void reportsTheSameWordingWhereNoConjunctionClosesTheSeries(@TempDir Path workspace) {
        assertEquals(
            1,
            new EnglishFindings(workspace, RULE).count(
                "The body becomes the reference when fans, media, teams use its authority."
            )
        );
    }
}
