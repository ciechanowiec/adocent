package eu.ciechanowiec.adocent.convert.pdf;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.document.engine.AsciidoctorEngine;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import lombok.SneakyThrows;
import org.asciidoctor.Options;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The production PDF counters follow the W3C sequences beyond the first symbol.
 */
class MarkerSequenceTest {

    private static final AsciidoctorEngine ENGINE = started();

    private static final Pattern PARAGRAPH = Pattern.compile("<p>(.*?)</p>");

    @SneakyThrows
    private static AsciidoctorEngine started() {
        AsciidoctorEngine engine = StyledEngine.engine();
        Path probe = Files.createTempFile("adocent-marker-probe", ".rb");
        probe.toFile().deleteOnExit();
        engine.requiring(ConvertWorkspace.copied("marker-probe.rb", probe).toString());
        return engine;
    }

    @ParameterizedTest
    @CsvSource(
        {
            "korean-consonant,0,0", "korean-consonant,1,ㄱ", "korean-consonant,14,ㅎ",
            "korean-consonant,15,ㄱㄱ", "korean-consonant,28,ㄱㅎ", "korean-consonant,29,ㄴㄱ",
            "hebrew,1,א", "hebrew,15,טו", "hebrew,16,טז", "hebrew,19,יט", "hebrew,21,כא",
            "hebrew,1000,א׳", "hebrew,11000,11000", "hebrew,0,0",
            "cjk-decimal,0,〇", "cjk-decimal,9,九", "cjk-decimal,10,一〇", "cjk-decimal,11,一一",
            "cjk-decimal,100,一〇〇", "cjk-decimal,-1,-1"
        }
    )
    void rendersTheExpectedCounter(String style, int value, String expected) {
        String source = "= Title\n:counter-style: " + style + "\n:counter-value: " + value + "\n\nMarker.\n";
        String rendered = ENGINE.converted(source, Options.builder().standalone(false).build());
        assertEquals(
            expected, PARAGRAPH.matcher(rendered).results().map(match -> match.group(1)).findFirst().orElse(rendered)
        );
    }
}
