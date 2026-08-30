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
        List<StructureLine> lines = new StructureReading(document).lines();
        Deque<Deque<ListLevel>> contexts = new ArrayDeque<>();
        contexts.push(new ArrayDeque<>());
        Collection<Finding> raised = new ArrayList<>();
        int nesting = 0;
        for (int at = 0; at < lines.size(); at += 1) {
            StructureLine line = lines.get(at);
            nesting = entered(contexts, nesting, line.nesting());
            nesting = exited(contexts, raised, nesting, line.nesting());
            read(lines, at, contexts.getFirst(), raised);
        }
        closeAll(contexts, raised);
        return List.copyOf(raised);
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
        Deque<Deque<ListLevel>> contexts, Collection<Finding> raised, int nesting, int target
    ) {
        int current = nesting;
        while (current > target) {
            close(contexts.pop(), raised);
            current -= 1;
        }
        return current;
    }

    private static void closeAll(
        Deque<Deque<ListLevel>> contexts, Collection<Finding> raised
    ) {
        while (!contexts.isEmpty()) {
            close(contexts.pop(), raised);
        }
    }

    private static void close(Deque<ListLevel> open, Collection<Finding> raised) {
        closed(open, raised, open.size());
    }

    private static void read(
        List<StructureLine> lines, int at, Deque<ListLevel> open, Collection<Finding> raised
    ) {
        StructureLine line = lines.get(at);
        if (!line.markup()) {
            return;
        }
        new ListMarker(line).written().ifPresentOrElse(
            marker -> counted(open, raised, marker, line),
            () -> ended(lines, at, open, raised)
        );
    }

    private static void ended(
        List<StructureLine> lines, int at, Deque<ListLevel> open, Collection<Finding> raised
    ) {
        if (ends(lines, at)) {
            closed(open, raised, open.size());
        }
    }

    private static void counted(
        Deque<ListLevel> open, Collection<Finding> raised, String marker, StructureLine line
    ) {
        if (open.stream().anyMatch(level -> level.marker().equals(marker))) {
            closed(open, raised, deeper(open, marker));
            open.push(open.pop().more());
        } else {
            open.push(ListLevel.opened(marker, line));
        }
    }

    private static int deeper(Collection<ListLevel> open, String marker) {
        return (int) open.stream().takeWhile(level -> !level.marker().equals(marker)).count();
    }

    private static void closed(Deque<ListLevel> open, Collection<Finding> raised, int levels) {
        for (int closing = 0; closing < levels; closing += 1) {
            ListLevel level = open.pop();
            if (level.lone()) {
                raised.add(finding(level));
            }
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
            level.first().written(),
            ("Single-item list: the `%s` list has one item where a list needs two or more, so write "
                + "the item as prose").formatted(level.marker())
        );
    }
}
