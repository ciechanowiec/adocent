package eu.ciechanowiec.adocent.facts.parse;

import eu.ciechanowiec.adocent.facts.ListItem;
import java.util.List;

/**
 * One native list member and the body attached to its opening.
 *
 * @param item       the existing item model
 * @param position   the one-based expanded source position
 * @param attached   whether the native item has child blocks
 * @param blockKinds the direct child block contexts
 */
public record ListMember(ListItem item, int position, boolean attached, List<String> blockKinds) {

    /**
     * Retains immutable native child contexts.
     */
    public ListMember {
        blockKinds = List.copyOf(blockKinds);
    }

    /**
     * Says whether another reading describes the same written item, whatever siblings it retains.
     *
     * @param other the reading to compare
     * @return whether both readings come from one place in the source
     */
    public boolean sameItem(ListMember other) {
        return this.position() == other.position() && this.item().span().equals(other.item().span());
    }
}
