package eu.ciechanowiec.adocent.document.engine;

import eu.ciechanowiec.adocent.document.inline.MacroBody;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A text of the body with the footnotes it marks set apart, since the notes print at the foot of the page.
 *
 * @param text  the text, with a marker where each note was written
 * @param notes the texts of the notes, in the order of their markers
 */
record NotedText(String text, List<String> notes) {

    private static final Pattern OPENING = Pattern.compile("(?U)footnote:([\\w-]*)\\[");

    /*
     * A marker prints small and raised, so it takes the room of about two characters of the text.
     */
    private static final String MARKER = "[]";

    private static final double LINE = 12.8;

    private static final double GAP = 2.2;

    private static final double CHARACTERS_PER_LINE = 122;

    NotedText {
        notes = List.copyOf(notes);
    }

    /**
     * Reads a text of the body.
     *
     * @param source the text as the sources write it
     * @param named  the named footnotes of the document
     * @return the text without its notes, and the notes as the page prints them
     */
    static NotedText read(String source, FootnoteTexts named) {
        Matcher opening = OPENING.matcher(source);
        StringBuilder text = new StringBuilder(source.length());
        List<String> notes = new ArrayList<>();
        int read = 0;
        while (opening.find(read)) {
            int end = closing(source, opening.end());
            text.append(source, read, opening.start()).append(MARKER);
            notes.add(named.printed(opening.group(1), source.substring(opening.end(), end)));
            read = Math.min(end + 1, source.length());
        }
        return new NotedText(text.append(source.substring(read)).toString(), notes);
    }

    private static int closing(String source, int from) {
        return new MacroBody(source, from).end().orElse(source.length());
    }

    /**
     * Gives the room the notes take at the foot of a page.
     *
     * @return their height in points, zero for a text without notes
     */
    double height() {
        return this.notes().stream()
            .mapToDouble(note -> PrintedText.lines(PrintedText.length(note), CHARACTERS_PER_LINE) * LINE + GAP)
            .sum();
    }
}
