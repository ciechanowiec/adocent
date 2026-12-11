package eu.ciechanowiec.adocent.rule.structure.list;

import eu.ciechanowiec.adocent.rule.structure.reading.StructureLine;
import java.util.List;

/**
 * The question of whether one line already belongs to a list item opened above it.
 *
 * <p>A prose line inside a list is either the wrapped remainder of an item or a block attached to an
 * item with a continuation, and neither of the two starts anything. Walking up the run the line sits
 * in answers which it is: a list marker means the run is the text of an item, a continuation marker
 * means the run is attached to an item, and a blank line or a heading means the run stands on its
 * own.
 *
 * @param lines the lines of the document, in the order the document writes them
 */
record MarkerAbove(List<StructureLine> lines) {

    private static final String CONTINUATION = "+";

    MarkerAbove {
        lines = List.copyOf(lines);
    }

    @Override
    public List<StructureLine> lines() {
        return List.copyOf(this.lines);
    }

    /**
     * Says whether the line at one position stands clear of any list item opened above it.
     *
     * <p>The question is asked this way round because every rule that asks it is looking for a line
     * that stands on its own, and a line an item already carries is the case each of them rules out.
     *
     * @param index the zero-based position of the line to ask about
     * @return whether no list item is open over that line
     */
    boolean clear(int index) {
        return new LinesAbove(this.lines()).from(index).stream()
            .filter(MarkerAbove::decisive)
            .findFirst()
            .filter(MarkerAbove::opens)
            .isEmpty();
    }

    /*
     * The walk stops at the first line that answers the question either way, so a line that neither
     * opens an item nor closes the run off is walked past rather than read as an answer.
     */
    private static boolean decisive(StructureLine line) {
        return opens(line) || line.token().isEmpty() || line.heading().isPresent();
    }

    private static boolean opens(StructureLine line) {
        return CONTINUATION.equals(line.token()) || new ListMarker(line).opensList();
    }
}
