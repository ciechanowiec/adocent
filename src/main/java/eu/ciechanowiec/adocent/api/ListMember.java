package eu.ciechanowiec.adocent.api;

import java.util.List;

/**
 * One native list member and the body attached to its opening.
 *
 * @param item       the existing item model
 * @param position   the one-based expanded source position
 * @param attached   whether the native item has child blocks
 * @param blockKinds the direct child block contexts, or unassessed for a legacy attached item
 */
public record ListMember(ListItem item, int position, boolean attached, List<String> blockKinds) {

    /**
     * Retains immutable native child contexts.
     */
    public ListMember {
        blockKinds = List.copyOf(blockKinds);
    }

    /**
     * Preserves construction without native child block-kind assessment.
     *
     * @param item     the existing item model
     * @param position the expanded position
     * @param attached whether child blocks exist
     */
    public ListMember(ListItem item, int position, boolean attached) {
        this(item, position, attached, attached ? List.of("unassessed") : List.of());
    }
}
