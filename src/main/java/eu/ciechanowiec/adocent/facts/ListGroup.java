package eu.ciechanowiec.adocent.facts;

import eu.ciechanowiec.adocent.api.Paragraph;
import java.util.List;
import java.util.Optional;

/**
 * An actual sibling group with its native introduction and local list depth.
 *
 * @param items             native siblings in their written order
 * @param introduction      the preceding paragraph or parent item wording
 * @param depth             the depth under direct list-item parents
 * @param ordered           whether the native group is ordered
 * @param position          the first item's expanded source position
 * @param parent            the direct native parent item, when this is a child group
 * @param afterContinuation whether an attached prose paragraph directly precedes this child group
 */
public record ListGroup(
    List<ListMember> items, Optional<Paragraph> introduction, int depth, boolean ordered, int position,
    Optional<ListMember> parent, boolean afterContinuation
) {

    /**
     * Retains immutable collections from the native parse.
     */
    public ListGroup {
        items = List.copyOf(items);
    }
}
