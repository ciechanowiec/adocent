package eu.ciechanowiec.adocent.convert.docx.writer.numbering;

import java.util.function.IntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.experimental.UtilityClass;

/**
 * How a numbering definition is written: its name, its short identifier and its nine levels.
 *
 * <p>The short identifier of a definition is the letter A followed by its name, filled with leading
 * zeros to eight characters and left as it is when it is longer.
 */
@UtilityClass
final class NumberingDefinition {

    private static final int IDENTIFIER = 8;

    /**
     * Writes a numbering definition.
     *
     * @param name  the name of the definition
     * @param level what gives each level of the definition, from zero
     * @return its markup
     */
    static String markup(String name, IntFunction<MarkerLevel> level) {
        String levels = IntStream.range(0, MarkerLevel.LEVELS).mapToObj(level).map(MarkerLevel::markup)
            .collect(Collectors.joining());
        String identifier = "A" + name;
        String filled = "0".repeat(Math.max(0, IDENTIFIER - identifier.length())) + identifier;
        return "<w:abstractNum w:abstractNumId=\"%s\"><w:nsid w:val=\"%s\" />".formatted(name, filled)
            + "<w:multiLevelType w:val=\"multilevel\" />" + levels + "</w:abstractNum>";
    }
}
