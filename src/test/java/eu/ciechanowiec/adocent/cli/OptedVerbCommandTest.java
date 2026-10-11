package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OptedVerbCommandTest {

    @Test
    void acceptsAnObjectBetweenTheVerbAndItsParticle(@TempDir Path root) {
        String language = "en";
        CommandRun run = QualifierRetirementCommandTest.prepared(
            root, language, "The supplier opts the account out of data sharing."
        );
        assertEquals(List.of(), CitationFormCommandTest.findings(run, language));
    }
}
