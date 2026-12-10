package eu.ciechanowiec.adocent.convert.docx;

import java.util.ArrayList;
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
final class VerbatimText {

    private static final char SPACE = 0x20;

    private static final char NO_BREAK = 0xA0;

    private static final String LINE_END = "\n";

    /**
     * Reads text as it stands.
     *
     * @param text the text
     * @return the lines of the text, with a line break between every two
     */
    static Inlines of(String text) {
        List<Inline> items = new ArrayList<>();
        String[] lines = text.split(LINE_END, -1);
        for (int index = 0; index < lines.length; index++) {
            if (index > 0) {
                items.add(new LineEnd());
            }
            if (!lines[index].isEmpty()) {
                items.add(new Characters(lines[index].replace(SPACE, NO_BREAK)));
            }
        }
        return new Inlines(items);
    }
}
