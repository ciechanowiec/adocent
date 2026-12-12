package eu.ciechanowiec.adocent.convert.docx.writer.content;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Characters;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inline;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * Text of the source read as it stands, the way the lines of a verse are read.
 *
 * <p>Every line end is a line break, those at either end of the text among them, and every space is
 * a no-break space, so that no reader joins two spaces into one or breaks a line where the source
 * does not. A line that holds nothing writes nothing between the breaks around it.
 */
@UtilityClass
public final class VerbatimText {

    private static final char SPACE = 0x20;

    private static final char NO_BREAK = 0xA0;

    private static final String LINE_END = "\n";

    /**
     * Reads text as it stands.
     *
     * @param text the text
     * @return the lines of the text, with a line break between every two
     */
    public static Inlines of(String text) {
        String[] lines = text.split(LINE_END, -1);
        List<Inline> items = new ArrayList<>(characters(lines[0]));
        Arrays.stream(lines, 1, lines.length).forEach(
            line -> {
                items.add(new LineEnd());
                items.addAll(characters(line));
            }
        );
        return new Inlines(items);
    }

    private static List<Inline> characters(String line) {
        return line.isEmpty() ? List.of() : List.of(new Characters(line.replace(SPACE, NO_BREAK)));
    }
}
