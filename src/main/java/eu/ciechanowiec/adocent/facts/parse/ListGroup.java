package eu.ciechanowiec.adocent.facts.parse;

import eu.ciechanowiec.adocent.facts.Paragraph;
import java.util.List;
import java.util.Optional;

/**
 * An actual sibling group with its native introduction and local list depth.
 *
 * @param items    native siblings in their written order
 * @param opening  the introductory wording and its native placement
 * @param depth    the depth under direct list-item parents
 * @param ordered  whether the native group is ordered
 * @param position the first item's expanded source position
 * @param parent   the direct native parent item, when this is a child group
 */
public record ListGroup(
    List<ListMember> items, ListIntroduction opening, int depth, boolean ordered, int position,
    Optional<ListMember> parent
) {

    /**
     * Retains immutable collections from the native parse.
     */
    public ListGroup {
        items = List.copyOf(items);
    }

    /**
     * Gives the preceding paragraph or parent item wording.
     *
     * @return the native introduction, when present
     */
    public Optional<Paragraph> introduction() {
        return this.opening().paragraph();
    }

    /**
     * Says whether attached prose directly precedes this child group.
     *
     * @return whether the group follows a continuation paragraph
     */
    public boolean afterContinuation() {
        return this.opening().afterContinuation();
    }

    /**
     * Says whether the introduction directly precedes the group without another block.
     *
     * @return whether the introduction is adjacent
     */
    public boolean introductionAdjacent() {
        return this.opening().adjacent();
    }
}
