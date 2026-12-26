package eu.ciechanowiec.adocent.rule.structure.list;

import eu.ciechanowiec.adocent.facts.parse.ListGroup;
import java.util.List;

/**
 * One list and the fragment lists of its document, which decide where its period belongs.
 *
 * <p>A fragment list and the fragment lists nested in it form one sentence, so a single period
 * closes them all. The last item of a nested list closes that sentence only when no enclosing
 * fragment list continues after it. Numbered prose around a list is no part of that sentence.
 *
 * @param group     the native siblings of this list
 * @param fragments every fragment list of the document
 */
record FragmentList(ListGroup group, List<ListGroup> fragments) {

    /**
     * Retains an immutable collection of the document's fragment lists.
     */
    FragmentList {
        fragments = List.copyOf(fragments);
    }

    /**
     * Says whether an item closes the whole list, its enclosing fragment lists included.
     *
     * @param index the zero-based place of the item among its siblings
     * @return whether the item ends with the period
     */
    boolean closes(int index) {
        return index == this.group().items().size() - 1 && !this.continued();
    }

    private boolean continued() {
        return this.group().parent().stream().anyMatch(
            parent -> this.fragments().stream().filter(
                outer -> outer.items().stream().anyMatch(parent::sameItem)
            ).anyMatch(
                outer -> !outer.items().getLast().sameItem(parent)
                    || new FragmentList(outer, this.fragments()).continued()
            )
        );
    }
}
