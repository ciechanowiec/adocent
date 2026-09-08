package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;

/**
 * Rejects a list level holding exactly one item.
 *
 * <p>A list enumerates parallel items, so a level of one item numbers nothing: there is no sibling
 * to order the item against, and its content belongs in the text of the parent item or in a
 * continuation attached to it. The rule is the list counterpart of the one that forbids a lone
 * subsection, and it applies at every level of both ladders.
 *
 * <p>A list written inside a table cell is a list of the same kind, so the rule reads it too. The
 * lines of a table carry the markup of a whole row at once, so a cell that carries markup of its own
 * is walked as a document of its own and every cell is counted apart from the others: a marker
 * written in one cell opens no level in the cell beside it.
 *
 * <p>The bibliography is a ledger rather than an enumeration, and a document resting on one source
 * legitimately lists one entry. Its entries carry no author-written wording, so they never open a
 * level here and never close one either.
 */
record LoneListItem() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return StructureReading.rule("LoneListItem");
    }

    @Override
    public List<Finding> findings(Document document) {
        Collection<ListLevel> lone = new ArrayList<>();
        new StructureReading(document).readings().forEach(lines -> walked(lines, lone));
        return lone.stream().map(LoneListItem::finding).toList();
    }

    /*
     * One walk of one document, which is the document itself as readily as a cell of a table in it.
     * A level opened inside a cell closes at the end of that cell, so an item written in one cell is
     * never counted against the level a cell beside it opened.
     */
    private static void walked(List<StructureLine> lines, Collection<ListLevel> lone) {
        Deque<Deque<ListLevel>> contexts = new ArrayDeque<>();
        contexts.push(new ArrayDeque<>());
        int nesting = 0;
        for (int at = 0; at < lines.size(); at += 1) {
            StructureLine line = lines.get(at);
            nesting = entered(contexts, nesting, line.nesting());
            nesting = exited(contexts, lone, nesting, line.nesting());
            read(lines, at, contexts.getFirst(), lone);
        }
        closeAll(contexts, lone);
    }

    private static int entered(Deque<Deque<ListLevel>> contexts, int nesting, int target) {
        int current = nesting;
        while (current < target) {
            contexts.push(new ArrayDeque<>());
            current += 1;
        }
        return current;
    }

    private static int exited(
        Deque<Deque<ListLevel>> contexts, Collection<ListLevel> lone, int nesting, int target
    ) {
        int current = nesting;
        while (current > target) {
            close(contexts.pop(), lone);
            current -= 1;
        }
        return current;
    }

    private static void closeAll(
        Deque<Deque<ListLevel>> contexts, Collection<ListLevel> lone
    ) {
        while (!contexts.isEmpty()) {
            close(contexts.pop(), lone);
        }
    }

    private static void close(Deque<ListLevel> open, Collection<ListLevel> lone) {
        ListLevel.closed(open, lone, open.size());
    }

    private static void read(
        List<StructureLine> lines, int at, Deque<ListLevel> open, Collection<ListLevel> lone
    ) {
        StructureLine line = lines.get(at);
        if (!line.markup()) {
            return;
        }
        new ListMarker(line).written().ifPresentOrElse(
            marker -> ListLevel.counted(open, lone, marker, line.written()),
            () -> ended(lines, at, open, lone)
        );
    }

    private static void ended(
        List<StructureLine> lines, int at, Deque<ListLevel> open, Collection<ListLevel> lone
    ) {
        if (ends(lines, at)) {
            close(open, lone);
        }
    }

    private static boolean ends(List<StructureLine> lines, int at) {
        return lines.get(at).heading().isPresent() || standalone(lines, at);
    }

    /*
     * A line stands on its own when it is prose of its own: neither a line a list may legally open
     * under nor a line that an item opened above it already carries.
     */
    private static boolean standalone(List<StructureLine> lines, int at) {
        return !new ListBoundary(lines.get(at)).reached() && new MarkerAbove(lines).clear(at);
    }

    private static Finding finding(ListLevel level) {
        return Finding.at(
            level.first(),
            ("Single-item list: the `%s` list has one item where a list needs two or more, so write "
                + "the item as prose").formatted(level.marker())
        );
    }
}
