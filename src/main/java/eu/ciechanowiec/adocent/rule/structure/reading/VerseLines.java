package eu.ciechanowiec.adocent.rule.structure.reading;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The lines a verse block shows a reader exactly as they were written.
 *
 * <p>A verse keeps the line breaks and the leading characters of its lines, so a dot or an asterisk
 * written at the start of a line of verse is the text of the verse rather than a list the renderer
 * refused to open. The parse reports such a block as prose all the same, which is why the lines of
 * one are named here and left out of the reading that says what the renderer swallowed.
 *
 * @param lines the lines of the document, in the order the document writes them
 */
record VerseLines(Collection<StructureLine> lines) {

    private static final Pattern DELIMITER = Pattern.compile("_{4,}");

    private static final String VERSE = "[verse";

    /**
     * Copies the lines so that the reading stays the reading it was made from.
     */
    VerseLines {
        lines = List.copyOf(lines);
    }

    @Override
    public Collection<StructureLine> lines() {
        return List.copyOf(this.lines);
    }

    /**
     * Gives every line written inside a verse block.
     *
     * @return the places of those lines, the delimiters of the block left out
     */
    Set<LinePlace> all() {
        Collection<LinePlace> found = new HashSet<>();
        boolean inside = false;
        boolean attributed = false;
        for (StructureLine line : this.lines()) {
            String token = line.token();
            boolean delimiter = DELIMITER.matcher(token).matches();
            inside = read(found, line, inside, delimiter);
            attributed = declared(token, attributed, delimiter);
            boolean opens = delimiter && attributed;
            inside = inside || opens;
        }
        return Set.copyOf(found);
    }

    /*
     * A delimiter closes the block it stands at the end of, and every other line inside one is a
     * line the verse shows.
     */
    private static boolean read(
        Collection<LinePlace> found, StructureLine line, boolean inside, boolean delimiter
    ) {
        if (!inside) {
            return false;
        }
        if (!delimiter) {
            found.add(LinePlace.of(line.written()));
        }
        return !delimiter;
    }

    /*
     * The attribute list of a block stands on the line above the delimiter that opens it, so what a
     * delimiter opens is read from the last line written above it that says anything at all.
     */
    private static boolean declared(String token, boolean attributed, boolean delimiter) {
        if (delimiter || token.isEmpty()) {
            return attributed;
        }
        return token.startsWith(VERSE);
    }
}
