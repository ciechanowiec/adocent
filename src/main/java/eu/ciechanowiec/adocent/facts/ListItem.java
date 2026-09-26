package eu.ciechanowiec.adocent.facts;

import java.util.List;
import java.util.Optional;

/**
 * One item of an ordered or unordered list.
 *
 * <p>The header is the prose written on the item's own line, and the continuations are the blocks
 * attached to the item below it. The siblings are the other items of the same list, each of them
 * stripped of its own header, siblings and continuations, so that walking from an item to its
 * neighbors never walks in a circle.
 *
 * @param marker        the marker the item is written with, such as an asterisk or a full stop
 * @param depth         the one-based nesting depth of the list the item belongs to
 * @param header        the prose written on the item's own line, when it carries any
 * @param siblings      the other items of the same list, in the order they are written
 * @param continuations the blocks attached to the item below its own line, in order
 * @param span          the source span beginning at the written marker, with separate header wording coordinates
 */
public record ListItem(
    String marker,
    int depth,
    Optional<Paragraph> header,
    List<ListItem> siblings,
    List<Paragraph> continuations,
    SourceSpan span
) implements DocumentElement {

    /**
     * Copies both lists so that the item stays the item it was read as.
     */
    public ListItem {
        siblings = List.copyOf(siblings);
        continuations = List.copyOf(continuations);
    }

    @Override
    public List<ListItem> siblings() {
        return List.copyOf(this.siblings);
    }

    @Override
    public List<Paragraph> continuations() {
        return List.copyOf(this.continuations);
    }
}
