package eu.ciechanowiec.adocent.rule.structure.list;

import eu.ciechanowiec.adocent.rule.structure.reading.StructureLine;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.regex.Pattern;

/**
 * The lines standing above one line, nearest first, as a list rule walks up to them.
 *
 * <p>Walking up a list is not walking up the file. A line the document does not write as wording is
 * stepped over rather than reported, and so is every line of a delimited block that a list item
 * attached to itself, because a table or an example between an item and its continuation is content
 * of that item rather than the boundary of the list. What is left is the line an author would point
 * at when asked what the marker below belongs to.
 *
 * @param lines the lines of the document, in the order the document writes them
 */
record LinesAbove(List<StructureLine> lines) {

    private static final Pattern DELIMITER = Pattern.compile("={4,}|\\*{4,}|_{4,}|--|\\|={3,}");

    LinesAbove {
        lines = List.copyOf(lines);
    }

    @Override
    public List<StructureLine> lines() {
        return List.copyOf(this.lines);
    }

    /**
     * Gives the lines standing above one position.
     *
     * @param index the zero-based position to walk up from, the line at it included
     * @return the lines above that position, nearest first, with stepped-over lines left out
     */
    List<StructureLine> from(int index) {
        List<StructureLine> written = this.lines();
        Collection<StructureLine> above = new ArrayList<>();
        Deque<String> blocks = new ArrayDeque<>();
        for (int at = Math.min(index, written.size() - 1); at >= 0; at -= 1) {
            StructureLine previous = written.get(at);
            String token = previous.token();
            if (!previous.excluded()) {
                read(above, blocks, previous, token);
            }
        }
        return List.copyOf(above);
    }

    private static void read(
        Collection<StructureLine> above, Deque<String> blocks, StructureLine previous, String token
    ) {
        if (DELIMITER.matcher(token).matches()) {
            stepped(blocks, token);
        } else if (blocks.isEmpty()) {
            above.add(previous);
        }
    }

    /*
     * The walk goes upward, so a closing delimiter is met before its opening one. Pushing on the
     * first and popping on the match is therefore the same counting as a downward walk performs, read
     * from the other end.
     */
    private static void stepped(Deque<String> blocks, String token) {
        if (token.equals(blocks.peek())) {
            blocks.pop();
        } else {
            blocks.push(token);
        }
    }
}
