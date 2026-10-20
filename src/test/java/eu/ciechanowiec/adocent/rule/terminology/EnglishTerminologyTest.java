package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.rule.EnglishText;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How the abbreviation rule reads an English document.
 *
 * <p>A clipping is matched as a whole word, so the full word and a longer word beginning with the
 * clipping, such as {@code configuration} after {@code config}, stay out of the finding.
 */
class EnglishTerminologyTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(strings = {"Change the config before the start.", "Open the conf file.", "Edit the cfg first."})
    void objectsToAClippedWord(String text) {
        assertEquals(1, new EnglishText(this.root).checked(new Abbreviations(), text).size(), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Open the configuration file in the text editor.", "The configurable limit is 40.",
            "The conference starts at noon."
        }
    )
    void acceptsTheFullWord(String text) {
        assertEquals(List.of(), new EnglishText(this.root).checked(new Abbreviations(), text), text);
    }
}
