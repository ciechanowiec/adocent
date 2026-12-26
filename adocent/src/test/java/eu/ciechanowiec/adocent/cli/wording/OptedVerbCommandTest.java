package eu.ciechanowiec.adocent.cli.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.SentenceProject;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OptedVerbCommandTest {

    @Test
    void acceptsAnObjectBetweenTheVerbAndItsParticle(@TempDir Path root) {
        String language = "en";
        CommandRun run = SentenceProject.prepared(
            root, language, "The supplier opts the account out of data sharing."
        );
        assertEquals(List.of(), LintAnswer.findings(run, language));
    }
}
