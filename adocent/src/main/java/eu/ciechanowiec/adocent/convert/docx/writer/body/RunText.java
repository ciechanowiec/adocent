package eu.ciechanowiec.adocent.convert.docx.writer.body;

import java.util.ArrayList;
import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * The inlines of one piece of running text, with the plain characters that become one run joined.
 *
 * <p>Plain characters that meet become one piece of characters, and so do characters on both sides of
 * a single space, with the space between them. Nothing else is joined, so a space that stands beside
 * anything but characters on both sides stays a run of its own.
 */
@UtilityClass
final class RunText {

    private static final int PAIR = 2;

    /**
     * Joins the plain characters of a piece of running text.
     *
     * @param items the inlines of the text
     * @return the inlines, with the characters that become one run joined
     */
    static List<Inline> joined(List<Inline> items) {
        List<Inline> joined = new ArrayList<>(items.size());
        items.forEach(inline -> appended(joined, inline));
        return joined;
    }

    private static void appended(List<Inline> joined, Inline inline) {
        if (inline instanceof Characters characters && !joined.isEmpty()) {
            joinedTo(joined, characters);
        } else {
            joined.add(inline);
        }
    }

    private static void joinedTo(List<Inline> joined, Characters characters) {
        if (joined.getLast() instanceof Characters previous) {
            joined.set(joined.size() - 1, previous.joined(characters));
        } else if (spaced(joined)) {
            joined.removeLast();
            Characters previous = (Characters) joined.removeLast();
            joined.add(previous.joined(new Characters(Space.TEXT)).joined(characters));
        } else {
            joined.add(characters);
        }
    }

    private static boolean spaced(List<Inline> joined) {
        return joined.getLast() instanceof Space && joined.size() >= PAIR
            && joined.get(joined.size() - PAIR) instanceof Characters;
    }
}
